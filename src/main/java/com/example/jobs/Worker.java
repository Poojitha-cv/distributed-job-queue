package com.example.jobs;

import jakarta.annotation.PreDestroy;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class Worker {
    private static final Logger log = LoggerFactory.getLogger(Worker.class);
    private final String id = UUID.randomUUID().toString();
    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
    private final JobRepository repo;
    private final Map<String, Handlers.JobHandler> handlers;
    @Value("${worker.enabled}") boolean enabled;
    @Value("${worker.threads}") int threads;
    @Value("${worker.backoff-seconds}") int backoff;
    @Value("${worker.stale-seconds}") int stale;
    private volatile boolean running = true;

    Worker(JobRepository repo, List<Handlers.JobHandler> list) {
        this.repo = repo;
        this.handlers = list.stream().collect(Collectors.toMap(Handlers.JobHandler::type, Function.identity()));
    }

    boolean supports(String type) { return handlers.containsKey(type); }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        if (!enabled) return;
        for (int i = 0; i < threads; i++) pool.submit(this::loop);
    }

    private void loop() {
        while (running) {
            try {
                UUID token = UUID.randomUUID();
                var job = repo.claim(id, token);
                if (job.isPresent()) run(job.get(), token);
                else Thread.sleep(500);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                log.error("Worker loop error", e);
                try { Thread.sleep(2000); } catch (InterruptedException x) { return; }
            }
        }
    }

    private void run(Job job, UUID token) {
        active.add(token);
        try {
            try {
                var handler = handlers.get(job.type);
                if (handler == null) throw new IllegalStateException("No handler for " + job.type);
                handler.handle(job);
            } catch (Exception e) {
                repo.fail(token, e.toString(), backoff);
                return;
            }
            repo.succeed(token);
        } finally {
            active.remove(token); // if saving the result failed, the job goes stale and is retried
        }
    }

    @Scheduled(fixedDelay = 5000)
    void heartbeat() {
        if (enabled) repo.seen(id);
        if (!active.isEmpty()) repo.heartbeat(active);
    }

    @Scheduled(fixedDelay = 10000)
    void reap() { repo.reap(stale); }

    @PreDestroy
    void stop() { running = false; pool.shutdownNow(); }
}
