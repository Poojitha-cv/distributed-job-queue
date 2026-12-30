select count(*) as jobs,
  count(*) / extract(epoch from max(finished_at) - min(created_at)) as jobs_per_second,
  percentile_cont(0.5) within group (order by finished_at - created_at) as p50,
  percentile_cont(0.95) within group (order by finished_at - created_at) as p95
from jobs where status = 'SUCCEEDED' and type = 'sleep';
