-- Self-registration: people request an account with just a username (status PENDING, no password
-- yet); an admin approves it, which generates their first password. Only admins manage users.
alter table app_user alter column password_hash drop not null;
alter table app_user add column status varchar(10) not null default 'ACTIVE';
alter table app_user add column admin boolean not null default false;
update app_user set admin = true where username = 'admin';
