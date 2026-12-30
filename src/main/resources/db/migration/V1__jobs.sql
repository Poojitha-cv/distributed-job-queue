create table jobs (
  id           bigint generated always as identity primary key,
  type         text        not null,
  payload      jsonb       not null,
  priority     int         not null,
  status       text        not null check (status in ('PENDING','RUNNING','SUCCEEDED','FAILED','DEAD')),
  attempts     int         not null default 0,
  max_attempts int         not null,
  run_at       timestamptz not null default now(),
  created_at   timestamptz not null default now(),
  started_at   timestamptz,
  finished_at  timestamptz,
  heartbeat_at timestamptz,
  worker_id    text,
  claim_token  uuid,
  last_error   text
);
create index jobs_ready on jobs (priority desc, run_at, id) where status in ('PENDING','FAILED');
create index jobs_running on jobs (heartbeat_at) where status = 'RUNNING';
