-- FAJR CHAMPIONS - Single Mosque Owner Bootstrap Script
-- Run this ONCE in Supabase SQL Editor AFTER creating the single Owner user in Authentication -> Users.
-- Replace OWNER_AUTH_USER_UUID and OWNER_FULL_NAME below.
-- Because of the partial unique index `uq_single_owner`, at most ONE OWNER can ever exist.

insert into public.profiles (
    id,
    role,
    full_name,
    preferred_language,
    is_active
) values (
    '00000000-0000-0000-0000-000000000000'::uuid, -- Replace with Owner auth.users.id
    'OWNER',
    'Mosque Imam / Owner',
    'ta',
    true
)
on conflict (id) do update set
    role = 'OWNER',
    full_name = excluded.full_name,
    is_active = true;
