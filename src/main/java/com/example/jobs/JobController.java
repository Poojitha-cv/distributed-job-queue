package com.example.jobs;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@RestController
public class JobController {
    record Submit(@NotBlank String type, @NotNull JsonNode payload, @Min(0) @Max(10) int priority, Instant runAt) {}

    private final JobRepository repo;
    private final Worker worker;
    private final JdbcClient db;
    JobController(JobRepository repo, Worker worker, JdbcClient db) { this.repo = repo; this.worker = worker; this.db = db; }

    private static long uid(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }

    @PostMapping("/jobs") @ResponseStatus(HttpStatus.CREATED)
    Job submit(@AuthenticationPrincipal Jwt jwt, @RequestHeader(value = "Idempotency-Key", required = false) String key,
               @Valid @RequestBody Submit in) {
        if (in.type().equals("winback") || !worker.supports(in.type())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown type");
        long user = uid(jwt);
        if (key != null) {
            var old = repo.findByUserIdAndIdempotencyKey(user, key);
            if (old.isPresent()) return old.get();
        }
        Job job = new Job();
        job.userId = user;
        job.idempotencyKey = key;
        job.type = in.type();
        job.payload = in.payload();
        job.priority = in.priority();
        if (in.runAt() != null) job.runAt = in.runAt();
        try { return repo.save(job); }
        catch (DataIntegrityViolationException e) { // same key submitted concurrently
            if (key == null) throw e;
            return repo.findByUserIdAndIdempotencyKey(user, key).orElseThrow(() -> e);
        }
    }

    @GetMapping("/jobs")
    List<Job> mine(@AuthenticationPrincipal Jwt jwt) { return repo.findTop100ByUserIdOrderByIdDesc(uid(jwt)); }

    @PostMapping("/jobs/{id}/cancel")
    void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        if (repo.cancel(id, uid(jwt)) == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Not cancellable");
    }

    @GetMapping("/admin/jobs")
    List<Job> all() { return repo.findTop100ByOrderByIdDesc(); }

    @PostMapping("/admin/jobs/{id}/rerun")
    void rerun(@PathVariable long id) {
        if (repo.rerun(id) == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Not Dead");
    }

    @GetMapping("/admin/workers")
    List<Map<String, Object>> workers() {
        return db.sql("select id, last_seen, last_seen > now() - interval '30 seconds' as alive from workers order by last_seen desc limit 50")
            .query().listOfRows();
    }

    @GetMapping("/metrics")
    Map<String, Object> metrics() {
        return db.sql("""
            select count(*) filter (where status in ('PENDING','FAILED')) as queue_size,
                   count(*) filter (where status = 'SUCCEEDED')::float
                     / nullif(count(*) filter (where status in ('SUCCEEDED','DEAD')), 0) as success_rate,
                   avg(extract(epoch from finished_at - started_at) * 1000)
                     filter (where status = 'SUCCEEDED') as avg_ms
            from jobs""").query().singleRow();
    }
}
