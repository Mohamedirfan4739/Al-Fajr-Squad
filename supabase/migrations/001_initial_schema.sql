-- FAJR CHAMPIONS - Supabase PostgreSQL Initial Schema
-- Single-Mosque, Fajr-Only Attendance, Exact +20 / -10 Coins, 30-Day Sweater Reward

create extension if not exists pgcrypto;

-- 1. Profiles (linked to auth.users, strictly OWNER or STUDENT, max 1 OWNER)
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    role text not null check (role in ('OWNER', 'STUDENT')),
    full_name text not null,
    preferred_language text not null default 'ta' check (preferred_language in ('ta', 'en')),
    fcm_token text,
    is_active boolean not null default true,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Enforce strictly ONE authorized Owner account for the entire mosque app
create unique index if not exists uq_single_owner
    on public.profiles (role)
    where role = 'OWNER';

-- 2. Students
create table if not exists public.students (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid unique not null references public.profiles(id) on delete cascade,
    student_code text unique not null,
    full_name text not null,
    age integer not null check (age between 4 and 25),
    guardian_name text not null,
    guardian_phone text not null,
    guardian_consent boolean not null check (guardian_consent = true),
    guardian_consent_at timestamptz not null default now(),
    coin_balance integer not null default 0,
    current_streak integer not null default 0,
    best_streak integer not null default 0,
    total_present integer not null default 0,
    total_absent integer not null default 0,
    is_active boolean not null default true,
    created_by uuid not null references public.profiles(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_students_active on public.students (is_active, full_name);

-- 3. App Settings (Singleton row id = 1 for the single mosque)
create table if not exists public.app_settings (
    id integer primary key default 1 check (id = 1),
    mosque_name_en text not null default 'Masjid Al-Fajr',
    mosque_name_ta text not null default 'மஸ்ஜித் அல்-பஜ்ர்',
    timezone text not null default 'Asia/Kolkata',
    fajr_start_time text not null default '05:00',
    fajr_end_time text not null default '06:15',
    auto_close_note text not null default 'Closing session marks all remaining unmarked active students Absent (-10 Fajr Coins).',
    updated_by uuid references public.profiles(id),
    updated_at timestamptz not null default now()
);

insert into public.app_settings (id)
values (1)
on conflict (id) do nothing;

-- 4. Prayer Sessions (STRICTLY FAJR ONLY, one session per mosque-local calendar day)
create table if not exists public.prayer_sessions (
    id uuid primary key default gen_random_uuid(),
    session_date date unique not null,
    prayer_type text not null default 'FAJR' check (prayer_type = 'FAJR'),
    status text not null default 'OPEN' check (status in ('OPEN', 'CLOSED')),
    opened_by uuid not null references public.profiles(id),
    opened_at timestamptz not null default now(),
    closed_by uuid references public.profiles(id),
    closed_at timestamptz
);

create index if not exists idx_prayer_sessions_date_desc on public.prayer_sessions (session_date desc);

-- 5. Attendance (once per student per Fajr session / date)
create table if not exists public.attendance (
    id uuid primary key default gen_random_uuid(),
    session_id uuid not null references public.prayer_sessions(id) on delete cascade,
    student_id uuid not null references public.students(id) on delete cascade,
    session_date date not null,
    status text not null check (status in ('PRESENT', 'ABSENT', 'APPROVED_LEAVE')),
    marked_by uuid not null references public.profiles(id),
    marked_at timestamptz not null default now(),
    updated_by uuid references public.profiles(id),
    updated_at timestamptz not null default now(),
    unique (session_id, student_id),
    unique (student_id, session_date)
);

create index if not exists idx_attendance_student_date on public.attendance (student_id, session_date desc);
create index if not exists idx_attendance_session on public.attendance (session_id);

-- 6. Coin Transactions (STRICT: ONLY +20 for Present, -10 for Absent / Approved Leave)
create table if not exists public.coin_transactions (
    id uuid primary key default gen_random_uuid(),
    student_id uuid not null references public.students(id) on delete cascade,
    attendance_id uuid not null references public.attendance(id) on delete cascade,
    session_date date not null,
    amount integer not null check (amount in (20, -10)),
    reason_type text not null check (reason_type in ('FAJR_PRESENT', 'FAJR_ABSENT', 'FAJR_APPROVED_LEAVE')),
    is_voided boolean not null default false,
    voided_at timestamptz,
    voided_by uuid references public.profiles(id),
    voided_reason text,
    created_at timestamptz not null default now()
);

create unique index if not exists uq_active_coin_tx_attendance
    on public.coin_transactions (attendance_id)
    where is_voided = false;

create unique index if not exists uq_active_coin_tx_student_date
    on public.coin_transactions (student_id, session_date)
    where is_voided = false;

create index if not exists idx_coin_tx_student_created
    on public.coin_transactions (student_id, created_at desc);

-- 7. Streaks
create table if not exists public.streaks (
    student_id uuid primary key references public.students(id) on delete cascade,
    current_streak integer not null default 0,
    best_streak integer not null default 0,
    streak_start_date date,
    last_present_date date,
    completed_30_day_cycles integer not null default 0,
    updated_at timestamptz not null default now()
);

-- 8. Rewards (30-Day Consecutive Fajr Streak -> ONE SWEATER ONLY)
create table if not exists public.rewards (
    id uuid primary key default gen_random_uuid(),
    student_id uuid not null references public.students(id) on delete cascade,
    reward_type text not null default 'SWEATER' check (reward_type = 'SWEATER'),
    milestone_cycle integer not null check (milestone_cycle >= 1),
    streak_days_achieved integer not null default 30 check (streak_days_achieved = 30),
    achieved_start_date date not null,
    achieved_end_date date not null,
    status text not null default 'UNLOCKED' check (status in ('UNLOCKED', 'DELIVERED')),
    unlocked_at timestamptz not null default now(),
    delivered_at timestamptz,
    delivered_by uuid references public.profiles(id),
    delivery_notes text,
    unique (student_id, achieved_end_date),
    unique (student_id, milestone_cycle)
);

create index if not exists idx_rewards_status on public.rewards (status, unlocked_at desc);

-- 9. Audit Logs (mandatory reason for every Owner attendance correction)
create table if not exists public.audit_logs (
    id uuid primary key default gen_random_uuid(),
    attendance_id uuid not null references public.attendance(id) on delete cascade,
    student_id uuid not null references public.students(id) on delete cascade,
    session_date date not null,
    actor_user_id uuid not null references public.profiles(id),
    action_type text not null default 'ATTENDANCE_CORRECTION' check (action_type in ('ATTENDANCE_CORRECTION')),
    previous_status text not null check (previous_status in ('PRESENT', 'ABSENT', 'APPROVED_LEAVE')),
    new_status text not null check (new_status in ('PRESENT', 'ABSENT', 'APPROVED_LEAVE')),
    previous_coin_amount integer not null check (previous_coin_amount in (20, -10)),
    new_coin_amount integer not null check (new_coin_amount in (20, -10)),
    reason text not null check (length(trim(reason)) >= 3),
    created_at timestamptz not null default now()
);

create index if not exists idx_audit_logs_created on public.audit_logs (created_at desc);

-- 10. Notifications (bilingual Tamil + English)
create table if not exists public.notifications (
    id uuid primary key default gen_random_uuid(),
    recipient_user_id uuid not null references public.profiles(id) on delete cascade,
    student_id uuid references public.students(id) on delete cascade,
    type text not null check (type in ('ATTENDANCE_UPDATE', 'STREAK_30_ACHIEVED', 'SWEATER_UNLOCKED', 'SWEATER_DELIVERED')),
    title_en text not null,
    title_ta text not null,
    body_en text not null,
    body_ta text not null,
    is_read boolean not null default false,
    payload jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now()
);

create index if not exists idx_notifications_recipient on public.notifications (recipient_user_id, created_at desc);
