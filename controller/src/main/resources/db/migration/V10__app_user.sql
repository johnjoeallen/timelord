-- Dashboard / admin-API users. A first admin is created on startup when this table is empty
-- (see AdminBootstrap); must_change_password forces a new password on first login.
create table app_user (
    id uuid primary key,
    username varchar(100) not null unique,
    password_hash varchar(100) not null,
    must_change_password boolean not null default false,
    enabled boolean not null default true,
    created_at timestamptz not null,
    updated_at timestamptz not null
);
