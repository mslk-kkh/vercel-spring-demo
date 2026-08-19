create table if not exists users (
    id         bigint generated always as identity primary key,
    name       text        not null,
    email      text        not null unique,
    created_at timestamptz not null default now()
);
