package com.example.jobs;

import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

public interface JobRepository extends JpaRepository<Job, Long> {

    Optional<Job> findByUserIdAndIdempotencyKey(Long userId, String key);
    List<Job> findTop100ByUserIdOrderByIdDesc(Long userId);
    List<Job> findTop100ByOrderByIdDesc();

    @Transactional @Modifying
    @Query(nativeQuery = true, value = "update jobs set status = 'CANCELLED' where id = :id and user_id = :userId and status in ('PENDING','FAILED')")
    int cancel(long id, long userId);

    @Transactional @Modifying
    @Query(nativeQuery = true, value = "update jobs set status = 'PENDING', attempts = 0, run_at = now(), last_error = null where id = :id and status = 'DEAD'")
    int rerun(long id);

    @Transactional @Modifying
    @Query(nativeQuery = true, value = "insert into workers(id, last_seen) values (:id, now()) on conflict (id) do update set last_seen = now()")
    int seen(String id);

    // SKIP LOCKED: concurrent workers never pick the same row
    @Transactional
    @Query(nativeQuery = true, value = """
        update jobs set status = 'RUNNING', attempts = attempts + 1, worker_id = :worker,
               claim_token = :token, started_at = now(), heartbeat_at = now(), finished_at = null
        where id = (select id from jobs
                    where status in ('PENDING','FAILED') and run_at <= now()
                    order by priority desc, run_at, id
                    for update skip locked limit 1)
        returning *""")
    Optional<Job> claim(String worker, UUID token);

    // The token check stops a worker that lost its job from overwriting the new owner's result
    @Transactional @Modifying
    @Query(nativeQuery = true, value = """
        update jobs set status = 'SUCCEEDED', finished_at = now(), last_error = null
        where claim_token = :token and status = 'RUNNING'""")
    int succeed(UUID token);

    @Transactional @Modifying
    @Query(nativeQuery = true, value = """
        update jobs set status = case when attempts >= max_attempts then 'DEAD' else 'FAILED' end,
               run_at = now() + (:backoff * power(2, attempts - 1)) * interval '1 second',
               finished_at = now(), last_error = :error
        where claim_token = :token and status = 'RUNNING'""")
    int fail(UUID token, String error, int backoff);

    // Hand a job back untouched: the interrupted run does not count as an attempt
    @Transactional @Modifying
    @Query(nativeQuery = true, value = """
        update jobs set status = 'PENDING', attempts = attempts - 1, claim_token = null, worker_id = null
        where claim_token = :token and status = 'RUNNING'""")
    int release(UUID token);

    @Transactional @Modifying
    @Query(nativeQuery = true, value = """
        update jobs set heartbeat_at = now()
        where claim_token in (:tokens) and status = 'RUNNING'""")
    int heartbeat(Collection<UUID> tokens);

    @Transactional @Modifying
    @Query(nativeQuery = true, value = """
        update jobs set status = case when attempts >= max_attempts then 'DEAD' else 'FAILED' end,
               run_at = now(), claim_token = null, last_error = 'worker heartbeat lost'
        where status = 'RUNNING' and heartbeat_at < now() - :stale * interval '1 second'""")
    int reap(int stale);
}
