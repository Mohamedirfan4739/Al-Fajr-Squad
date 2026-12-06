-- FAJR CHAMPIONS - Row Level Security & Atomic Backend RPC Functions
-- All attendance, coin (+20 / -10), streak, and sweater reward mutations happen atomically on the server.

-- Helper: Check if current authenticated user is the single active OWNER
create or replace function public.is_owner()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1
        from public.profiles
        where id = auth.uid()
          and role = 'OWNER'
          and is_active = true
    );
$$;

-- Helper: Get current authenticated student's ID
create or replace function public.current_student_id()
returns uuid
language sql
stable
security definer
set search_path = public
as $$
    select id
    from public.students
    where profile_id = auth.uid()
    limit 1;
$$;

-- Helper: Get mosque-local today's calendar date from app_settings.timezone (never trusts device clock)
create or replace function public.mosque_today_date()
returns date
language sql
stable
security definer
set search_path = public
as $$
    select (now() at time zone coalesce((select timezone from public.app_settings where id = 1), 'Asia/Kolkata'))::date;
$$;

-- Enable RLS on all tables
alter table public.profiles enable row level security;
alter table public.students enable row level security;
alter table public.app_settings enable row level security;
alter table public.prayer_sessions enable row level security;
alter table public.attendance enable row level security;
alter table public.coin_transactions enable row level security;
alter table public.streaks enable row level security;
alter table public.rewards enable row level security;
alter table public.audit_logs enable row level security;
alter table public.notifications enable row level security;

-- PROFILES policies
create policy "profiles_select_own_or_owner"
    on public.profiles for select
    to authenticated
    using (id = auth.uid() or public.is_owner());

-- Prevent direct client role/status tampering; preferences updated via RPC
create policy "profiles_update_owner_only"
    on public.profiles for update
    to authenticated
    using (public.is_owner())
    with check (public.is_owner());

-- STUDENTS policies (Owner manages; Student reads own only; no client INSERT/DELETE)
create policy "students_select_own_or_owner"
    on public.students for select
    to authenticated
    using (profile_id = auth.uid() or public.is_owner());

create policy "students_update_owner_only"
    on public.students for update
    to authenticated
    using (public.is_owner())
    with check (public.is_owner());

-- APP SETTINGS policies
create policy "app_settings_select_authenticated"
    on public.app_settings for select
    to authenticated
    using (true);

create policy "app_settings_update_owner_only"
    on public.app_settings for update
    to authenticated
    using (public.is_owner())
    with check (public.is_owner());

-- PRAYER SESSIONS policies (Owner reads & writes via RPC; students can read sessions)
create policy "prayer_sessions_select_authenticated"
    on public.prayer_sessions for select
    to authenticated
    using (true);

-- ATTENDANCE policies (Students read own only; Owner reads all; writes ONLY via RPC)
create policy "attendance_select_own_or_owner"
    on public.attendance for select
    to authenticated
    using (public.is_owner() or student_id = public.current_student_id());

-- COIN TRANSACTIONS policies (Students read own only; writes ONLY via RPC)
create policy "coin_transactions_select_own_or_owner"
    on public.coin_transactions for select
    to authenticated
    using (public.is_owner() or student_id = public.current_student_id());

-- STREAKS policies (Students read own only; writes ONLY via RPC)
create policy "streaks_select_own_or_owner"
    on public.streaks for select
    to authenticated
    using (public.is_owner() or student_id = public.current_student_id());

-- REWARDS policies (Students read own only; writes ONLY via RPC)
create policy "rewards_select_own_or_owner"
    on public.rewards for select
    to authenticated
    using (public.is_owner() or student_id = public.current_student_id());

-- AUDIT LOGS policies (Owner reads all; writes ONLY via RPC)
create policy "audit_logs_select_owner_only"
    on public.audit_logs for select
    to authenticated
    using (public.is_owner());

-- NOTIFICATIONS policies (Recipients read own only; Owner sees own)
create policy "notifications_select_own"
    on public.notifications for select
    to authenticated
    using (recipient_user_id = auth.uid());

-- =====================================================================
-- SAFE USER RPCs (Language, FCM Token, Notification Read)
-- =====================================================================

create or replace function public.update_my_profile_preferences(
    p_preferred_language text default null,
    p_fcm_token text default null
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    if p_preferred_language is not null and p_preferred_language not in ('ta', 'en') then
        raise exception 'Unsupported language: %', p_preferred_language;
    end if;

    update public.profiles
    set
        preferred_language = coalesce(p_preferred_language, preferred_language),
        fcm_token = coalesce(p_fcm_token, fcm_token),
        updated_at = now()
    where id = auth.uid();
end;
$$;

create or replace function public.mark_notification_read(p_notification_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    update public.notifications
    set is_read = true
    where id = p_notification_id
      and recipient_user_id = auth.uid();
end;
$$;

-- =====================================================================
-- INTERNAL ENGINE: Exact Coins + Consecutive 30-Day Streak + Sweater
-- =====================================================================

create or replace function public.recalculate_student_metrics(p_student_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_coin_balance integer := 0;
    v_total_present integer := 0;
    v_total_absent integer := 0;
    v_run_length integer := 0;
    v_run_start date := null;
    v_prev_date date := null;
    v_last_present_date date := null;
    v_best_streak integer := 0;
    v_today date := public.mosque_today_date();
    v_valid_end_dates date[] := '{}';
    v_block_start date;
    v_next_cycle integer;
    v_student_name text;
    v_student_profile_id uuid;
    v_owner_profile_id uuid;
    v_completed_cycles integer := 0;
    rec record;
begin
    select full_name, profile_id
    into v_student_name, v_student_profile_id
    from public.students
    where id = p_student_id;

    if v_student_profile_id is null then
        raise exception 'Student not found: %', p_student_id;
    end if;

    select id into v_owner_profile_id
    from public.profiles
    where role = 'OWNER'
    limit 1;

    -- Exact coin balance = sum of non-voided +20 / -10 transactions
    select coalesce(sum(amount), 0)
    into v_coin_balance
    from public.coin_transactions
    where student_id = p_student_id
      and is_voided = false;

    -- Attendance counts
    select
        coalesce(count(*) filter (where status = 'PRESENT'), 0),
        coalesce(count(*) filter (where status in ('ABSENT', 'APPROVED_LEAVE')), 0)
    into v_total_present, v_total_absent
    from public.attendance
    where student_id = p_student_id;

    -- Deterministic consecutive-day streak traversal ordered by session_date ASC
    for rec in
        select session_date, status
        from public.attendance
        where student_id = p_student_id
        order by session_date asc
    loop
        if rec.status = 'PRESENT' then
            if v_prev_date is not null and rec.session_date = (v_prev_date + 1) then
                v_run_length := v_run_length + 1;
            else
                v_run_length := 1;
                v_run_start := rec.session_date;
            end if;
            v_prev_date := rec.session_date;
            v_last_present_date := rec.session_date;

            if v_run_length > v_best_streak then
                v_best_streak := v_run_length;
            end if;

            -- Every 30 consecutive Present days unlocks ONE sweater reward (zero bonus coins)
            if v_run_length > 0 and (v_run_length % 30) = 0 then
                v_block_start := rec.session_date - 29;
                v_valid_end_dates := array_append(v_valid_end_dates, rec.session_date);

                if not exists (
                    select 1
                    from public.rewards
                    where student_id = p_student_id
                      and achieved_end_date = rec.session_date
                ) then
                    select coalesce(max(milestone_cycle), 0) + 1
                    into v_next_cycle
                    from public.rewards
                    where student_id = p_student_id;

                    insert into public.rewards (
                        student_id,
                        reward_type,
                        milestone_cycle,
                        streak_days_achieved,
                        achieved_start_date,
                        achieved_end_date,
                        status
                    ) values (
                        p_student_id,
                        'SWEATER',
                        v_next_cycle,
                        30,
                        v_block_start,
                        rec.session_date,
                        'UNLOCKED'
                    );

                    -- Notify Student: Sweater Unlocked (Zero bonus coins)
                    insert into public.notifications (
                        recipient_user_id,
                        student_id,
                        type,
                        title_en,
                        title_ta,
                        body_en,
                        body_ta,
                        payload
                    ) values (
                        v_student_profile_id,
                        p_student_id,
                        'SWEATER_UNLOCKED',
                        '30-Day Fajr Sweater Unlocked!',
                        '30-நாள் பஜ்ர் ஸ்வெட்டர் பரிசு திறக்கப்பட்டது!',
                        format('MashaAllah %s! You completed 30 consecutive Fajr prayers and unlocked ONE Sweater reward.', v_student_name),
                        format('மாஷா அல்லாஹ் %s! தொடர்ந்து 30 நாட்கள் பஜ்ர் தொழுகையில் கலந்து கொண்டு ஒரு ஸ்வெட்டர் பரிசைப் பெற்றுள்ளீர்கள்.', v_student_name),
                        jsonb_build_object('student_id', p_student_id, 'milestone_cycle', v_next_cycle)
                    );

                    -- Notify Owner: 30-day streak achieved by student
                    if v_owner_profile_id is not null then
                        insert into public.notifications (
                            recipient_user_id,
                            student_id,
                            type,
                            title_en,
                            title_ta,
                            body_en,
                            body_ta,
                            payload
                        ) values (
                            v_owner_profile_id,
                            p_student_id,
                            'STREAK_30_ACHIEVED',
                            '30-Day Fajr Achievement',
                            '30-நாள் பஜ்ர் சாதனை',
                            format('%s completed 30 consecutive Fajr days! One sweater reward is ready for delivery.', v_student_name),
                            format('%s தொடர்ந்து 30 நாட்கள் பஜ்ர் தொழுகையை நிறைவு செய்துள்ளார்! ஒரு ஸ்வெட்டர் பரிசு வழங்கத் தயார்.', v_student_name),
                            jsonb_build_object('student_id', p_student_id, 'student_name', v_student_name, 'milestone_cycle', v_next_cycle)
                        );
                    end if;
                end if;
            end if;
        else
            -- ABSENT or APPROVED_LEAVE resets consecutive streak
            v_run_length := 0;
            v_run_start := null;
            v_prev_date := null;
        end if;
    end loop;

    -- Remove any UNLOCKED (undelivered) reward invalidated by an Owner attendance correction
    delete from public.rewards
    where student_id = p_student_id
      and status = 'UNLOCKED'
      and not (achieved_end_date = any(v_valid_end_dates));

    -- If the latest Present date was before yesterday in mosque-local calendar, streak is broken
    if v_prev_date is not null and v_prev_date < (v_today - 1) then
        v_run_length := 0;
        v_run_start := null;
    end if;

    select count(*)
    into v_completed_cycles
    from public.rewards
    where student_id = p_student_id;

    update public.students
    set
        coin_balance = v_coin_balance,
        current_streak = v_run_length,
        best_streak = v_best_streak,
        total_present = v_total_present,
        total_absent = v_total_absent,
        updated_at = now()
    where id = p_student_id;

    insert into public.streaks (
        student_id,
        current_streak,
        best_streak,
        streak_start_date,
        last_present_date,
        completed_30_day_cycles,
        updated_at
    ) values (
        p_student_id,
        v_run_length,
        v_best_streak,
        v_run_start,
        v_last_present_date,
        v_completed_cycles,
        now()
    )
    on conflict (student_id) do update set
        current_streak = excluded.current_streak,
        best_streak = excluded.best_streak,
        streak_start_date = excluded.streak_start_date,
        last_present_date = excluded.last_present_date,
        completed_30_day_cycles = excluded.completed_30_day_cycles,
        updated_at = now();
end;
$$;

-- =====================================================================
-- OWNER RPCs
-- =====================================================================

-- 1. Open or fetch today's single Fajr session (mosque-local calendar date)
create or replace function public.get_or_open_today_fajr_session()
returns public.prayer_sessions
language plpgsql
security definer
set search_path = public
as $$
declare
    v_today date := public.mosque_today_date();
    v_session public.prayer_sessions;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    select * into v_session
    from public.prayer_sessions
    where session_date = v_today;

    if v_session.id is null then
        insert into public.prayer_sessions (
            session_date,
            prayer_type,
            status,
            opened_by
        ) values (
            v_today,
            'FAJR',
            'OPEN',
            auth.uid()
        )
        returning * into v_session;
    end if;

    return v_session;
end;
$$;

-- Helper: map status -> exact coin delta (+20 or -10 ONLY) & reason_type
create or replace function public.fajr_coin_delta(p_status text)
returns integer
language plpgsql
immutable
as $$
begin
    if p_status = 'PRESENT' then
        return 20;
    elsif p_status in ('ABSENT', 'APPROVED_LEAVE') then
        return -10;
    else
        raise exception 'Invalid attendance status: %', p_status;
    end if;
end;
$$;

create or replace function public.fajr_coin_reason(p_status text)
returns text
language plpgsql
immutable
as $$
begin
    if p_status = 'PRESENT' then
        return 'FAJR_PRESENT';
    elsif p_status = 'ABSENT' then
        return 'FAJR_ABSENT';
    elsif p_status = 'APPROVED_LEAVE' then
        return 'FAJR_APPROVED_LEAVE';
    else
        raise exception 'Invalid attendance status: %', p_status;
    end if;
end;
$$;

-- 2. Mark single student attendance atomically (once per student per session)
create or replace function public.mark_fajr_attendance(
    p_session_id uuid,
    p_student_id uuid,
    p_status text
)
returns public.attendance
language plpgsql
security definer
set search_path = public
as $$
declare
    v_session public.prayer_sessions;
    v_attendance public.attendance;
    v_amount integer;
    v_reason text;
    v_student_profile_id uuid;
    v_student_name text;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    if p_status not in ('PRESENT', 'ABSENT', 'APPROVED_LEAVE') then
        raise exception 'Invalid attendance status: %', p_status;
    end if;

    select * into v_session
    from public.prayer_sessions
    where id = p_session_id
    for update;

    if v_session.id is null then
        raise exception 'Fajr session not found';
    end if;

    if v_session.status <> 'OPEN' then
        raise exception 'Fajr session is closed. Use attendance correction instead.';
    end if;

    if exists (
        select 1
        from public.attendance
        where session_id = p_session_id
          and student_id = p_student_id
    ) then
        raise exception 'Attendance already recorded for this student in this Fajr session.';
    end if;

    select profile_id, full_name
    into v_student_profile_id, v_student_name
    from public.students
    where id = p_student_id and is_active = true;

    if v_student_profile_id is null then
        raise exception 'Active student not found';
    end if;

    v_amount := public.fajr_coin_delta(p_status);
    v_reason := public.fajr_coin_reason(p_status);

    insert into public.attendance (
        session_id,
        student_id,
        session_date,
        status,
        marked_by
    ) values (
        p_session_id,
        p_student_id,
        v_session.session_date,
        p_status,
        auth.uid()
    )
    returning * into v_attendance;

    insert into public.coin_transactions (
        student_id,
        attendance_id,
        session_date,
        amount,
        reason_type
    ) values (
        p_student_id,
        v_attendance.id,
        v_session.session_date,
        v_amount,
        v_reason
    );

    perform public.recalculate_student_metrics(p_student_id);

    insert into public.notifications (
        recipient_user_id,
        student_id,
        type,
        title_en,
        title_ta,
        body_en,
        body_ta,
        payload
    ) values (
        v_student_profile_id,
        p_student_id,
        'ATTENDANCE_UPDATE',
        'Today''s Fajr Attendance',
        'இன்றைய பஜ்ர் வருகை',
        case
            when p_status = 'PRESENT' then format('Present for Fajr (%s): +20 Fajr Coins.', v_session.session_date)
            when p_status = 'APPROVED_LEAVE' then format('Approved Leave for Fajr (%s): -10 Fajr Coins.', v_session.session_date)
            else format('Absent for Fajr (%s): -10 Fajr Coins.', v_session.session_date)
        end,
        case
            when p_status = 'PRESENT' then format('பஜ்ர் வருகை (%s): +20 பஜ்ர் நாணயங்கள்.', v_session.session_date)
            when p_status = 'APPROVED_LEAVE' then format('அனுமதி விடுப்பு (%s): -10 பஜ்ர் நாணயங்கள்.', v_session.session_date)
            else format('பஜ்ர் வரவில்லை (%s): -10 பஜ்ர் நாணயங்கள்.', v_session.session_date)
        end,
        jsonb_build_object('session_date', v_session.session_date, 'status', p_status, 'coins', v_amount)
    );

    return v_attendance;
end;
$$;

-- 3. Batch mark unmarked students in an OPEN Fajr session
create or replace function public.mark_batch_fajr_attendance(
    p_session_id uuid,
    p_entries jsonb
)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    v_item jsonb;
    v_count integer := 0;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    for v_item in select * from jsonb_array_elements(p_entries)
    loop
        if not exists (
            select 1
            from public.attendance
            where session_id = p_session_id
              and student_id = (v_item->>'student_id')::uuid
        ) then
            perform public.mark_fajr_attendance(
                p_session_id,
                (v_item->>'student_id')::uuid,
                v_item->>'status'
            );
            v_count := v_count + 1;
        end if;
    end loop;

    return v_count;
end;
$$;

-- 4. Close Fajr session & auto-mark all remaining unmarked active students ABSENT (-10 coins)
create or replace function public.close_fajr_session(p_session_id uuid)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    v_session public.prayer_sessions;
    v_student record;
    v_auto_marked integer := 0;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    select * into v_session
    from public.prayer_sessions
    where id = p_session_id
    for update;

    if v_session.id is null then
        raise exception 'Fajr session not found';
    end if;

    if v_session.status = 'CLOSED' then
        return 0;
    end if;

    for v_student in
        select s.id
        from public.students s
        where s.is_active = true
          and not exists (
              select 1
              from public.attendance a
              where a.session_id = p_session_id
                and a.student_id = s.id
          )
    loop
        perform public.mark_fajr_attendance(p_session_id, v_student.id, 'ABSENT');
        v_auto_marked := v_auto_marked + 1;
    end loop;

    update public.prayer_sessions
    set
        status = 'CLOSED',
        closed_by = auth.uid(),
        closed_at = now()
    where id = p_session_id;

    return v_auto_marked;
end;
$$;

-- 5. Correct attendance with mandatory reason + audit log + atomic coin & streak recalculation
create or replace function public.correct_fajr_attendance(
    p_attendance_id uuid,
    p_new_status text,
    p_reason text
)
returns public.attendance
language plpgsql
security definer
set search_path = public
as $$
declare
    v_old public.attendance;
    v_updated public.attendance;
    v_old_amount integer;
    v_new_amount integer;
    v_new_reason text;
    v_student_profile_id uuid;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    if p_new_status not in ('PRESENT', 'ABSENT', 'APPROVED_LEAVE') then
        raise exception 'Invalid attendance status: %', p_new_status;
    end if;

    if p_reason is null or length(trim(p_reason)) < 3 then
        raise exception 'A mandatory reason (at least 3 characters) is required to correct attendance.';
    end if;

    select * into v_old
    from public.attendance
    where id = p_attendance_id
    for update;

    if v_old.id is null then
        raise exception 'Attendance record not found';
    end if;

    if v_old.status = p_new_status then
        return v_old;
    end if;

    v_old_amount := public.fajr_coin_delta(v_old.status);
    v_new_amount := public.fajr_coin_delta(p_new_status);
    v_new_reason := public.fajr_coin_reason(p_new_status);

    -- Void existing active coin transaction cleanly while keeping immutable ledger history
    update public.coin_transactions
    set
        is_voided = true,
        voided_at = now(),
        voided_by = auth.uid(),
        voided_reason = trim(p_reason)
    where attendance_id = p_attendance_id
      and is_voided = false;

    update public.attendance
    set
        status = p_new_status,
        updated_by = auth.uid(),
        updated_at = now()
    where id = p_attendance_id
    returning * into v_updated;

    insert into public.coin_transactions (
        student_id,
        attendance_id,
        session_date,
        amount,
        reason_type
    ) values (
        v_old.student_id,
        p_attendance_id,
        v_old.session_date,
        v_new_amount,
        v_new_reason
    );

    insert into public.audit_logs (
        attendance_id,
        student_id,
        session_date,
        actor_user_id,
        action_type,
        previous_status,
        new_status,
        previous_coin_amount,
        new_coin_amount,
        reason
    ) values (
        p_attendance_id,
        v_old.student_id,
        v_old.session_date,
        auth.uid(),
        'ATTENDANCE_CORRECTION',
        v_old.status,
        p_new_status,
        v_old_amount,
        v_new_amount,
        trim(p_reason)
    );

    perform public.recalculate_student_metrics(v_old.student_id);

    select profile_id into v_student_profile_id
    from public.students
    where id = v_old.student_id;

    insert into public.notifications (
        recipient_user_id,
        student_id,
        type,
        title_en,
        title_ta,
        body_en,
        body_ta,
        payload
    ) values (
        v_student_profile_id,
        v_old.student_id,
        'ATTENDANCE_UPDATE',
        'Fajr Attendance Corrected',
        'பஜ்ர் வருகை திருத்தப்பட்டது',
        format('Attendance for %s was updated to %s (%s coins).', v_old.session_date, p_new_status, v_new_amount),
        format('%s தேதிக்கான பஜ்ர் வருகை %s (%s நாணயங்கள்) என திருத்தப்பட்டது.', v_old.session_date, p_new_status, v_new_amount),
        jsonb_build_object('session_date', v_old.session_date, 'status', p_new_status, 'coins', v_new_amount)
    );

    return v_updated;
end;
$$;

-- 6. Mark Sweater reward as Delivered (Owner only)
create or replace function public.mark_sweater_delivered(
    p_reward_id uuid,
    p_notes text default null
)
returns public.rewards
language plpgsql
security definer
set search_path = public
as $$
declare
    v_reward public.rewards;
    v_student_profile_id uuid;
    v_student_name text;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    select * into v_reward
    from public.rewards
    where id = p_reward_id
    for update;

    if v_reward.id is null then
        raise exception 'Reward record not found';
    end if;

    if v_reward.status = 'DELIVERED' then
        return v_reward;
    end if;

    update public.rewards
    set
        status = 'DELIVERED',
        delivered_at = now(),
        delivered_by = auth.uid(),
        delivery_notes = nullif(trim(coalesce(p_notes, '')), '')
    where id = p_reward_id
    returning * into v_reward;

    select profile_id, full_name
    into v_student_profile_id, v_student_name
    from public.students
    where id = v_reward.student_id;

    insert into public.notifications (
        recipient_user_id,
        student_id,
        type,
        title_en,
        title_ta,
        body_en,
        body_ta,
        payload
    ) values (
        v_student_profile_id,
        v_reward.student_id,
        'SWEATER_DELIVERED',
        'Sweater Reward Delivered!',
        'ஸ்வெட்டர் பரிசு வழங்கப்பட்டது!',
        format('Alhamdulillah %s! Your 30-day Fajr Sweater reward has been delivered.', v_student_name),
        format('அல்ஹம்துலில்லாஹ் %s! உங்களின் 30-நாள் பஜ்ர் ஸ்வெட்டர் பரிசு வழங்கப்பட்டது.', v_student_name),
        jsonb_build_object('reward_id', v_reward.id, 'milestone_cycle', v_reward.milestone_cycle)
    );

    return v_reward;
end;
$$;
