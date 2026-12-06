-- Reassert the exact PostgREST RPC signature and refresh its schema cache.
-- This function only creates/reopens the date's single Fajr session; it does not
-- create attendance rows or alter historical attendance/coin data.
create or replace function public.get_or_open_fajr_session(
    p_session_date date
)
returns public.prayer_sessions
language plpgsql
security definer
set search_path = public
as $$
declare
    v_session public.prayer_sessions;
begin
    if not public.is_owner() then
        raise exception 'Owner permission required';
    end if;

    if p_session_date is null then
        raise exception 'Attendance date is required';
    end if;

    insert into public.prayer_sessions (
        session_date,
        prayer_type,
        status,
        opened_by,
        opened_at,
        closed_by,
        closed_at
    )
    values (
        p_session_date,
        'FAJR',
        'OPEN',
        auth.uid(),
        now(),
        null,
        null
    )
    on conflict (session_date) do update
        set status = 'OPEN',
            opened_by = auth.uid(),
            opened_at = now(),
            closed_by = null,
            closed_at = null;

    select *
    into v_session
    from public.prayer_sessions
    where session_date = p_session_date;

    return v_session;
end;
$$;

revoke all on function public.get_or_open_fajr_session(date) from public;
grant execute on function public.get_or_open_fajr_session(date) to authenticated;

notify pgrst, 'reload schema';
