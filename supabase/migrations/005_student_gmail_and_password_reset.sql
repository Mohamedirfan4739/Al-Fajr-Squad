-- FAJR CHAMPIONS - Migration 005: Add real Gmail to students table and password reset support

alter table public.students
    add column if not exists gmail text;

create unique index if not exists uq_students_gmail_lower
    on public.students (lower(gmail))
    where gmail is not null;

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.students'::regclass
          and conname = 'chk_students_gmail_valid'
    ) then
        alter table public.students
            add constraint chk_students_gmail_valid
            check (gmail is null or (gmail ~* '^[^\s@]+@[^\s@]+\.[^\s@]+$' and not gmail ~* '\.local$'));
    end if;
end $$;
