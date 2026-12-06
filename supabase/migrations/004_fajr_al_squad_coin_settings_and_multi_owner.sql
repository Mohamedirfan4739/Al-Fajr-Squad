-- FAJR AL SQUAD - Migration 004:
-- 1. Support multiple authorized Mosque Owners (remove uq_single_owner, store owner email & created_by, protect role escalation).
-- 2. Owner-configurable Coin Settings in app_settings (default +20 / -10 / -10) applied to future attendance only.
-- 3. Protect student coin_balance and streak metrics from direct client edits without official transactions.
-- 4. Administrative audit trail (admin_audit_logs) recording which Owner performed each admin action.
-- 5. Notify all active Owners on 30-day streak milestones.

-- =====================================================================
-- 1. MULTI-OWNER SUPPORT
-- =====================================================================

drop index if exists public.uq_single_owner;

alter table public.profiles
    add column if not exists email text,
    add column if not exists created_by uuid references public.profiles(id);

create unique index if not exists uq_profiles_email_lower
    on public.profiles (lower(email))
    where email is not null;

-- Prevent any non-service-role client from changing a profile's role via PostgREST
create or replace function public.prevent_client_role_escalation()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if new.role is distinct from old.role
       and coalesce(current_setting('request.jwt.claim.role', true), '') = 'authenticated' then
        raise exception 'Profile role cannot be modified directly.';
    end if;
    return new;
end;
$$;

drop trigger if exists trg_prevent_client_role_escalation on public.profiles;
create trigger trg_prevent_client_role_escalation
    before update on public.profiles
    for each row
    execute function public.prevent_client_role_escalation();

-- =====================================================================
-- 2. CONFIGURABLE COIN SETTINGS ON app_settings
-- =====================================================================

alter table public.app_settings
    add column if not exists present_coins integer not null default 20,
    add column if not exists absent_coins integer not null default -10,
    add column if not exists approved_leave_coins integer not null default -10;

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.app_settings'::regclass
          and conname = 'chk_app_settings_present_coins'
    ) then
        alter table public.app_settings
            add constraint chk_app_settings_present_coins
            check (present_coins between 1 and 1000);
    end if;

    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.app_settings'::regclass
          and conname = 'chk_app_settings_absent_coins'
    ) then
        alter table public.app_settings
            add constraint chk_app_settings_absent_coins
            check (absent_coins between -1000 and 0);
    end if;

    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.app_settings'::regclass
          and conname = 'chk_app_settings_approved_leave_coins'
    ) then
        alter table public.app_settings
            add constraint chk_app_settings_approved_leave_coins
            check (approved_leave_coins between -1000 and 0);
    end if;
end $$;

-- Drop old hardcoded (20, -10) check constraints on coin_transactions and audit_logs
-- while preserving all existing historical rows untouched.
do $$
declare
    r record;
begin
    for r in
        select c.conname
        from pg_constraint c
        where c.conrelid = 'public.coin_transactions'::regclass
          and c.contype = 'c'
          and pg_get_constraintdef(c.oid) like '%20%'
          and pg_get_constraintdef(c.oid) like '%-10%'
    loop
        execute format('alter table public.coin_transactions drop constraint %I', r.conname);
    end loop;

    for r in
        select c.conname
        from pg_constraint c
        where c.conrelid = 'public.audit_logs'::regclass
          and c.contype = 'c'
          and pg_get_constraintdef(c.oid) like '%20%'
          and pg_get_constraintdef(c.oid) like '%-10%'
    loop
        execute format('alter table public.audit_logs drop constraint %I', r.conname);
    end loop;
end $$;

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.coin_transactions'::regclass
          and conname = 'chk_coin_transactions_amount_range'
    ) then
        alter table public.coin_transactions
            add constraint chk_coin_transactions_amount_range
            check (amount between -1000 and 1000);
    end if;

    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.audit_logs'::regclass
          and conname = 'chk_audit_logs_prev_coin_range'
    ) then
        alter table public.audit_logs
            add constraint chk_audit_logs_prev_coin_range
            check (previous_coin_amount between -1000 and 1000);
    end if;

    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.audit_logs'::regclass
          and conname = 'chk_audit_logs_new_coin_range'
    ) then
        alter table public.audit_logs
            add constraint chk_audit_logs_new_coin_range
            check (new_coin_amount between -1000 and 1000);
    end if;
end $$;

-- =====================================================================
-- 3. ADMINISTRATIVE AUDIT TRAIL (Owner Actions)
-- =====================================================================

create table if not exists public.admin_audit_logs (
    id uuid primary key default gen_random_uuid(),
    actor_user_id uuid not null references public.profiles(id),
    action_type text not null check (
        action_type in (
            'OWNER_CREATED',
            'COIN_SETTINGS_UPDATED',
            'MOSQUE_SETTINGS_UPDATED',
            'STUDENT_CREATED',
            'STUDENT_UPDATED',
            'SWEATER_DELIVERED'
        )
    ),
    target_id uuid,
    summary text not null,
    details jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now()
);

create index if not exists idx_admin_audit_logs_created
    on public.admin_audit_logs (created_at desc);

alter table public.admin_audit_logs enable row level security;

drop policy if exists "admin_audit_logs_select_owner_only" on public.admin_audit_logs;
create policy "admin_audit_logs_select_owner_only"
    on public.admin_audit_logs for select
    to authenticated
    using (public.is_owner());

-- =====================================================================
-- 4. PROTECT STUDENT COIN BALANCES FROM DIRECT EDITS
-- =====================================================================

create or replace function public.protect_student_metrics()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if (
        new.coin_balance is distinct from old.coin_balance
        or new.current_streak is distinct from old.current_streak
        or new.best_streak is distinct from old.best_streak
        or new.total_present is distinct from old.total_present
        or new.total_absent is distinct from old.total_absent
    ) and coalesce(current_setting('fajr.allow_metrics_update', true), 'false') <> 'true' then
        raise exception 'Student coin balance and metrics can only be modified through recorded attendance transactions.';
    end if;
    return new;
end;
$$;

drop trigger if exists trg_protect_student_metrics on public.students;
create trigger trg_protect_student_metrics
    before update on public.students
    for each row
    execute function public.protect_student_metrics();

-- =====================================================================
-- 5. DYNAMIC COIN LOOKUP & UPDATED SERVER FUNCTIONS
-- =====================================================================

create or replace function public.fajr_coin_delta(p_status text)
returns integer
language plpgsql
stable
security definer
set search_path = public
as $$
declare
    v_present integer;
    v_absent integer;
    v_leave integer;
begin
    select
        coalesce(present_coins, 20),
        coalesce(absent_coins, -10),
        coalesce(approved_leave_coins, -10)
    into v_present, v_absent, v_leave
    from public.app_settings
    where id = 1;

    if p_status = 'PRESENT' then
        return coalesce(v_present, 20);
    elsif p_status = 'ABSENT' then
        return coalesce(v_absent, -10);
    elsif p_status = 'APPROVED_LEAVE' then
        return coalesce(v_leave, -10);
    else
        raise exception 'Invalid attendance status: %', p_status;
    end if;
end;
$$;

-- Update recalculate_student_metrics to allow metrics trigger & notify ALL active Owners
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
    v_owner_rec record;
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

    select coalesce(sum(amount), 0)
    into v_coin_balance
    from public.coin_transactions
    where student_id = p_student_id
      and is_voided = false;

    select
        coalesce(count(*) filter (where status = 'PRESENT'), 0),
        coalesce(count(*) filter (where status in ('ABSENT', 'APPROVED_LEAVE')), 0)
    into v_total_present, v_total_absent
    from public.attendance
    where student_id = p_student_id;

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

                    -- Notify ALL active Mosque Owners
                    for v_owner_rec in
                        select id
                        from public.profiles
                        where role = 'OWNER'
                          and is_active = true
                    loop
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
                            v_owner_rec.id,
                            p_student_id,
                            'STREAK_30_ACHIEVED',
                            '30-Day Fajr Achievement',
                            '30-நாள் பஜ்ர் சாதனை',
                            format('%s completed 30 consecutive Fajr days! One sweater reward is ready for delivery.', v_student_name),
                            format('%s தொடர்ந்து 30 நாட்கள் பஜ்ர் தொழுகையை நிறைவு செய்துள்ளார்! ஒரு ஸ்வெட்டர் பரிசு வழங்கத் தயார்.', v_student_name),
                            jsonb_build_object('student_id', p_student_id, 'student_name', v_student_name, 'milestone_cycle', v_next_cycle)
                        );
                    end loop;
                end if;
            end if;
        else
            v_run_length := 0;
            v_run_start := null;
            v_prev_date := null;
        end if;
    end loop;

    delete from public.rewards
    where student_id = p_student_id
      and status = 'UNLOCKED'
      and not (achieved_end_date = any(v_valid_end_dates));

    if v_prev_date is not null and v_prev_date < (v_today - 1) then
        v_run_length := 0;
        v_run_start := null;
    end if;

    select count(*)
    into v_completed_cycles
    from public.rewards
    where student_id = p_student_id;

    perform set_config('fajr.allow_metrics_update', 'true', true);

    update public.students
    set
        coin_balance = v_coin_balance,
        current_streak = v_run_length,
        best_streak = v_best_streak,
        total_present = v_total_present,
        total_absent = v_total_absent,
        updated_at = now()
    where id = p_student_id;

    perform set_config('fajr.allow_metrics_update', 'false', true);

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

-- Update mark_fajr_attendance to format configured coin amounts dynamically in notifications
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
    v_amount_label text;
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
    v_amount_label := case when v_amount > 0 then '+' || v_amount::text else v_amount::text end;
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
            when p_status = 'PRESENT' then format('Present for Fajr (%s): %s Fajr Coins.', v_session.session_date, v_amount_label)
            when p_status = 'APPROVED_LEAVE' then format('Approved Leave for Fajr (%s): %s Fajr Coins.', v_session.session_date, v_amount_label)
            else format('Absent for Fajr (%s): %s Fajr Coins.', v_session.session_date, v_amount_label)
        end,
        case
            when p_status = 'PRESENT' then format('பஜ்ர் வருகை (%s): %s பஜ்ர் நாணயங்கள்.', v_session.session_date, v_amount_label)
            when p_status = 'APPROVED_LEAVE' then format('அனுமதி விடுப்பு (%s): %s பஜ்ர் நாணயங்கள்.', v_session.session_date, v_amount_label)
            else format('பஜ்ர் வரவில்லை (%s): %s பஜ்ர் நாணயங்கள்.', v_session.session_date, v_amount_label)
        end,
        jsonb_build_object('session_date', v_session.session_date, 'status', p_status, 'coins', v_amount)
    );

    return v_attendance;
end;
$$;

-- Update correct_fajr_attendance to preserve historical coin amount when computing previous_coin_amount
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
    v_new_amount_label text;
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

    select amount into v_old_amount
    from public.coin_transactions
    where attendance_id = p_attendance_id
      and is_voided = false
    limit 1;

    if v_old_amount is null then
        v_old_amount := public.fajr_coin_delta(v_old.status);
    end if;

    v_new_amount := public.fajr_coin_delta(p_new_status);
    v_new_amount_label := case when v_new_amount > 0 then '+' || v_new_amount::text else v_new_amount::text end;
    v_new_reason := public.fajr_coin_reason(p_new_status);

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
        format('Attendance for %s was updated to %s (%s coins).', v_old.session_date, p_new_status, v_new_amount_label),
        format('%s தேதிக்கான பஜ்ர் வருகை %s (%s நாணயங்கள்) என திருத்தப்பட்டது.', v_old.session_date, p_new_status, v_new_amount_label),
        jsonb_build_object('session_date', v_old.session_date, 'status', p_new_status, 'coins', v_new_amount)
    );

    return v_updated;
end;
$$;

-- Update mark_sweater_delivered to also record admin_audit_logs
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

    insert into public.admin_audit_logs (
        actor_user_id,
        action_type,
        target_id,
        summary,
        details
    ) values (
        auth.uid(),
        'SWEATER_DELIVERED',
        v_reward.id,
        format('Marked sweater #%s delivered for %s', v_reward.milestone_cycle, v_student_name),
        jsonb_build_object('student_id', v_reward.student_id, 'milestone_cycle', v_reward.milestone_cycle)
    );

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

-- =====================================================================
-- 6. OWNER RPCs: UPDATE COIN SETTINGS & MOSQUE SETTINGS
-- =====================================================================

create or replace function public.update_coin_settings(
    p_present_coins integer,
    p_absent_coins integer,
    p_approved_leave_coins integer
)
returns public.app_settings
language plpgsql
security definer
set search_path = public
as $$
declare
    v_old public.app_settings;
    v_updated public.app_settings;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    if p_present_coins is null or p_present_coins < 1 or p_present_coins > 1000 then
        raise exception 'Present coins must be between 1 and 1000.';
    end if;

    if p_absent_coins is null or p_absent_coins > 0 or p_absent_coins < -1000 then
        raise exception 'Absent coins must be between -1000 and 0.';
    end if;

    if p_approved_leave_coins is null or p_approved_leave_coins > 0 or p_approved_leave_coins < -1000 then
        raise exception 'Approved leave coins must be between -1000 and 0.';
    end if;

    select * into v_old
    from public.app_settings
    where id = 1
    for update;

    update public.app_settings
    set
        present_coins = p_present_coins,
        absent_coins = p_absent_coins,
        approved_leave_coins = p_approved_leave_coins,
        updated_by = auth.uid(),
        updated_at = now()
    where id = 1
    returning * into v_updated;

    insert into public.admin_audit_logs (
        actor_user_id,
        action_type,
        target_id,
        summary,
        details
    ) values (
        auth.uid(),
        'COIN_SETTINGS_UPDATED',
        null,
        format(
            'Coin settings updated: Present +%s, Absent %s, Approved Leave %s',
            p_present_coins,
            p_absent_coins,
            p_approved_leave_coins
        ),
        jsonb_build_object(
            'previous_present_coins', v_old.present_coins,
            'previous_absent_coins', v_old.absent_coins,
            'previous_approved_leave_coins', v_old.approved_leave_coins,
            'new_present_coins', p_present_coins,
            'new_absent_coins', p_absent_coins,
            'new_approved_leave_coins', p_approved_leave_coins
        )
    );

    return v_updated;
end;
$$;

create or replace function public.update_mosque_settings(
    p_mosque_name_en text,
    p_mosque_name_ta text,
    p_timezone text,
    p_fajr_start_time text,
    p_fajr_end_time text
)
returns public.app_settings
language plpgsql
security definer
set search_path = public
as $$
declare
    v_updated public.app_settings;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    if trim(coalesce(p_mosque_name_en, '')) = '' or trim(coalesce(p_mosque_name_ta, '')) = '' then
        raise exception 'Mosque name in English and Tamil is required.';
    end if;

    if trim(coalesce(p_timezone, '')) = '' then
        raise exception 'Timezone is required.';
    end if;

    update public.app_settings
    set
        mosque_name_en = trim(p_mosque_name_en),
        mosque_name_ta = trim(p_mosque_name_ta),
        timezone = trim(p_timezone),
        fajr_start_time = trim(p_fajr_start_time),
        fajr_end_time = trim(p_fajr_end_time),
        updated_by = auth.uid(),
        updated_at = now()
    where id = 1
    returning * into v_updated;

    insert into public.admin_audit_logs (
        actor_user_id,
        action_type,
        target_id,
        summary,
        details
    ) values (
        auth.uid(),
        'MOSQUE_SETTINGS_UPDATED',
        null,
        format('Mosque settings updated (%s)', trim(p_mosque_name_en)),
        jsonb_build_object(
            'mosque_name_en', trim(p_mosque_name_en),
            'mosque_name_ta', trim(p_mosque_name_ta),
            'timezone', trim(p_timezone),
            'fajr_start_time', trim(p_fajr_start_time),
            'fajr_end_time', trim(p_fajr_end_time)
        )
    );

    return v_updated;
end;
$$;
