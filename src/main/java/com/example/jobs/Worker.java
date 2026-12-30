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
    // Two pools, so shutdown can interrupt the jobs without interrupting the threads that save the result
    private final ExecutorService loops = Executors.newVirtualThreadPerTaskExecutor();
    private final ExecutorService tasks = Executors.newVirtualThreadPerTaskExecutor();
    private final JobRepository repo;
    private final Map<String, Handlers.JobHandler> handlers;
    @Value("${worker.enabled}") boolean enabled;
    @Value("${worker.threads}") int threads;
    @Value("${worker.backoff-seconds}") int backoff;
    @Value("${worker.stale-seconds}") int stale;
    @Value("${worker.timeout-seconds}") int timeout;
    private volatile boolean running = true;

    Worker(JobRepository repo, List<Handlers.JobHandler> list) {
        this.repo = repo;
        this.handlers = list.stream().collect(Collectors.toMap(Handlers.JobHandler::type, Function.identity()));
    }

    boolean supports(String type) { return handlers.containsKey(type); }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        if (!enabled) return;
        for (int i = 0; i < threads; i++) loops.submit(this::loop);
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
            String error = execute(job);
            if (error == null) repo.succeed(token);
            else if (!running) repo.release(token); // we are shutting down: not the job's fault
            else repo.fail(token, error, backoff);
        } finally {
            active.remove(token); // if saving the result failed, the job goes stale and is retried
        }
    }

    /** Runs the handler with a time limit. Returns null on success, otherwise the error. */
    private String execute(Job job) {
        var handler = handlers.get(job.type);
        if (handler == null) return "No handler for " + job.type;
        Future<?> task = null;
        try {
            task = tasks.submit(() -> { handler.handle(job); return null; });
            task.get(timeout, TimeUnit.SECONDS);
            return null;
        } catch (TimeoutException e) {
            task.cancel(true); // interrupts the handler
            return "Timed out after " + timeout + " seconds";
        } catch (ExecutionException e) {
            return e.getCause().toString();
        } catch (InterruptedException | RejectedExecutionException e) {
            return "Worker shutting down";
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
    void stop() throws InterruptedException {
        running = false;
        tasks.shutdownNow(); // interrupt the running jobs
        loops.shutdown();    // give the worker threads time to hand the jobs back
        if (!loops.awaitTermination(5, TimeUnit.SECONDS)) {
            loops.shutdownNow(); // a job ignored the interrupt: stop waiting for it
            loops.awaitTermination(2, TimeUnit.SECONDS);
        }
    }
}
