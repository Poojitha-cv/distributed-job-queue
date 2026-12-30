package com.example.jobs;

import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.*;

@Configuration
public class Handlers {
    /** Must be safe to run more than once. Use job.id as the deduplication key. */
    public interface JobHandler {
        String type();
        void handle(Job job) throws Exception;
    }

    private static JobHandler of(String type, Action action) {
        return new JobHandler() {
            public String type() { return type; }
            public void handle(Job job) throws Exception { action.run(job); }
        };
    }
    private interface Action { void run(Job job) throws Exception; }

    @Bean JobHandler email() {
        return of("email", j -> LoggerFactory.getLogger("email").info("Pretend email for job {}: {}", j.id, j.payload));
    }
    @Bean JobHandler sleep() { return of("sleep", j -> Thread.sleep(j.payload.path("ms").asLong(1000))); }
    @Bean JobHandler alwaysFails() {
        return of("fail", j -> { throw new IllegalStateException("demo failure"); });
    }
}
