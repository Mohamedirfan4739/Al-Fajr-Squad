-- FAJR AL SQUAD - Migration 005:
-- 1. Allow authorized Owners to open/select any Fajr attendance date at any time of day (no time-window restriction).
-- 2. Harden idempotency on batch attendance submissions to prevent duplicate attendance or coin transactions on retries/double-taps.
-- 3. Store created_by actor UUID on coin_transactions for complete auditability while keeping submission timestamp separate from session_date.

alter table public.coin_transactions
    add column if not exists created_by uuid references public.profiles(id);

-- Open or fetch a Fajr session for any chosen date at any time of day (Owner only)
create or replace function public.get_or_open_fajr_session(
    p_session_date date default null
)
returns public.prayer_sessions
language plpgsql
security definer
set search_path = public
as $$
declare
    v_target_date date := coalesce(p_session_date, public.mosque_today_date());
    v_session public.prayer_sessions;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    insert into public.prayer_sessions (
        session_date,
        prayer_type,
        status,
        opened_by
    ) values (
        v_target_date,
        'FAJR',
        'OPEN',
        auth.uid()
    )
    on conflict (session_date) do nothing;

    select * into v_session
    from public.prayer_sessions
    where session_date = v_target_date;

    return v_session;
end;
$$;

-- Keep legacy RPC working for backward compatibility
create or replace function public.get_or_open_today_fajr_session()
returns public.prayer_sessions
language plpgsql
security definer
set search_path = public
as $$
begin
    return public.get_or_open_fajr_session(public.mosque_today_date());
end;
$$;

-- Harden mark_fajr_attendance:
-- - Strictly Owner only
-- - No time-of-day restriction
-- - Prevents duplicate attendance & coin transactions by both session_id and session_date
-- - Stores actual submission timestamp (now()) separately from session_date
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

    if exists (
        select 1
        from public.attendance
        where (session_id = p_session_id or session_date = v_session.session_date)
          and student_id = p_student_id
    ) then
        raise exception 'Attendance already recorded for this student on %.', v_session.session_date;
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
        marked_by,
        marked_at
    ) values (
        p_session_id,
        p_student_id,
        v_session.session_date,
        p_status,
        auth.uid(),
        now()
    )
    returning * into v_attendance;

    insert into public.coin_transactions (
        student_id,
        attendance_id,
        session_date,
        amount,
        reason_type,
        created_by
    ) values (
        p_student_id,
        v_attendance.id,
        v_session.session_date,
        v_amount,
        v_reason,
        auth.uid()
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

-- Idempotent batch attendance submission with row lock on session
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
    v_session public.prayer_sessions;
    v_item jsonb;
    v_student_id uuid;
    v_count integer := 0;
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

    for v_item in select * from jsonb_array_elements(p_entries)
    loop
        v_student_id := (v_item->>'student_id')::uuid;
        if not exists (
            select 1
            from public.attendance
            where (session_id = p_session_id or session_date = v_session.session_date)
              and student_id = v_student_id
        ) then
            perform public.mark_fajr_attendance(
                p_session_id,
                v_student_id,
                v_item->>'status'
            );
            v_count := v_count + 1;
        end if;
    end loop;

    return v_count;
end;
$$;

-- Update correct_fajr_attendance to also populate created_by on new coin_transactions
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
        reason_type,
        created_by
    ) values (
        v_old.student_id,
        p_attendance_id,
        v_old.session_date,
        v_new_amount,
        v_new_reason,
        auth.uid()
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
