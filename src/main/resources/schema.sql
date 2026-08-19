-- Matches the existing public.users table; skipped entirely when it is already present.
create table if not exists public.users (
    user_id    integer generated always as identity primary key,
    username   varchar(100) not null,
    email      varchar(255) not null,
    created_at timestamp    not null default now()
);
