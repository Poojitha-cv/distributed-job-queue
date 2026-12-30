package com.example.jobs;

import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

/** Everything under /admin needs the ADMIN role (see SecurityConfig). */
@RestController
@RequestMapping("/admin/winback")
public class WinBackController {
    private final JdbcClient db;
    WinBackController(JdbcClient db) { this.db = db; }

    @PostMapping("/run")
    Map<String, Integer> run(@AuthenticationPrincipal Jwt jwt) {
        // Plain SQL picks the customers, not the AI
        int created = db.sql("""
            insert into jobs (type, payload, priority, status, attempts, max_attempts, run_at, user_id, idempotency_key)
            select 'winback', jsonb_build_object('customerId', c.id), 0, 'PENDING', 0, 8, now(), ?,
                   'winback:' || c.id || ':' || current_date
            from customers c
            where not c.do_not_contact
              and coalesce((select max(at) from activity a where a.customer_id = c.id), c.signed_up_at) < now() - interval '30 days'
              and not exists (select 1 from jobs j where j.type = 'winback' and j.payload->>'customerId' = c.id::text
                              and j.status in ('PENDING','RUNNING','FAILED','WAITING_APPROVAL','DEAD'))
              and not exists (select 1 from messages m where m.customer_id = c.id and m.status = 'SENT'
                              and m.decided_at > now() - interval '30 days')
            on conflict (user_id, idempotency_key) do nothing""")
            .param(Long.parseLong(jwt.getSubject())).update();
        return Map.of("created", created);
    }

    @GetMapping
    List<Map<String, Object>> messages() {
        return db.sql("""
            select m.job_id, c.name, m.subject, m.body, m.reason, m.status,
                   (select string_agg(s.tool || ' ' || s.ms || ' ms', ', ' order by s.step_no)
                    from job_steps s where s.job_id = m.job_id) as steps
            from messages m join customers c on c.id = m.customer_id
            order by (m.status = 'PENDING_APPROVAL') desc, m.id desc limit 100""").query().listOfRows();
    }

    @PostMapping("/{jobId}/approve") @Transactional
    void approve(@PathVariable long jobId) {
        decide(jobId, "SENT", "SUCCEEDED");
        LoggerFactory.getLogger("email").info("Pretend send for job {}. No real message is sent.", jobId);
    }

    @PostMapping("/{jobId}/reject") @Transactional
    void reject(@PathVariable long jobId) { decide(jobId, "REJECTED", "CANCELLED"); }

    private void decide(long jobId, String messageStatus, String jobStatus) {
        // Only a waiting message can change, so a double click cannot send twice
        int changed = db.sql("""
            update messages m set status = ?, decided_at = now() from customers c
            where m.job_id = ? and m.status = 'PENDING_APPROVAL' and c.id = m.customer_id
              and (? = 'REJECTED' or not c.do_not_contact)""")
            .params(messageStatus, jobId, messageStatus).update();
        if (changed == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot do that");
        db.sql("update jobs set status = ? where id = ? and status = 'WAITING_APPROVAL'").params(jobStatus, jobId).update();
    }
}
