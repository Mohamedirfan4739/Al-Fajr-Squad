-- Reopening a selected Fajr date lets an Owner record still-unmarked students at any hour.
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

    insert into public.prayer_sessions (session_date, prayer_type, status, opened_by)
    values (v_target_date, 'FAJR', 'OPEN', auth.uid())
    on conflict (session_date) do update
        set status = 'OPEN', opened_by = auth.uid(), opened_at = now(),
            closed_by = null, closed_at = null;

    select * into v_session from public.prayer_sessions where session_date = v_target_date;
    return v_session;
end;
$$;

-- Attendance remains an explicit Owner action. Closing a session no longer invents
-- Absent marks or coin transactions for students the Owner did not record.
create or replace function public.close_fajr_session(p_session_id uuid)
returns integer
language plpgsql
security definer
set search_path = public
as $$
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    update public.prayer_sessions
    set status = 'CLOSED',
        closed_by = auth.uid(),
        closed_at = now()
    where id = p_session_id;

    if not found then
        raise exception 'Fajr session not found';
    end if;

    return 0;
end;
$$;

-- Attendance and coin changes continue to be available only through the
-- SECURITY DEFINER Owner-checked RPCs. Students retain SELECT-only RLS access.
revoke insert, update, delete on public.attendance from authenticated;
revoke insert, update, delete on public.coin_transactions from authenticated;
