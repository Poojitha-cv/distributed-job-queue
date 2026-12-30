create table users (
  id bigint generated always as identity primary key,
  email text not null unique,
  password_hash text not null,
  role text not null check (role in ('USER','ADMIN'))
);
create table workers (id text primary key, last_seen timestamptz not null);
alter table jobs add user_id bigint references users(id), add idempotency_key text;
alter table jobs add unique (user_id, idempotency_key);
alter table jobs drop constraint jobs_status_check;
alter table jobs add constraint jobs_status_check
  check (status in ('PENDING','RUNNING','SUCCEEDED','FAILED','DEAD','CANCELLED'));
