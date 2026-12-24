package com.example.jobs;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(properties = {"worker.enabled=false", "worker.backoff-seconds=0", "jwt.secret=test-secret-test-secret-test-secret"})
class QueueTest {
    @Container @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:17");
    @Autowired JobRepository repo;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach void clean() { repo.deleteAll(); }

    private Job add(int maxAttempts) {
        Job j = new Job();
        j.type = "email";
        j.payload = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        j.maxAttempts = maxAttempts;
        return repo.save(j);
    }

    @Test void eachJobIsClaimedOnce() throws Exception {
        IntStream.range(0, 50).forEach(i -> add(5));
        try (var pool = Executors.newFixedThreadPool(8)) {
            Callable<Optional<Job>> claim = () -> repo.claim("w", UUID.randomUUID());
            var ids = new ArrayList<Long>();
            for (var f : pool.invokeAll(Collections.nCopies(50, claim))) f.get().ifPresent(j -> ids.add(j.id));
            assertEquals(50, new HashSet<>(ids).size());
            assertEquals(50, ids.size());
        }
    }

    @Test void retriesThenDies() {
        Job j = add(2);
        for (int i = 0; i < 2; i++) {
            UUID t = UUID.randomUUID();
            repo.claim("w", t).orElseThrow();
            repo.fail(t, "boom", 0);
        }
        assertEquals(Job.Status.DEAD, repo.findById(j.id).orElseThrow().status);
    }

    @Test void staleJobIsRequeuedAndOldOwnerIgnored() {
        add(5);
        UUID old = UUID.randomUUID();
        repo.claim("crashed", old).orElseThrow();
        jdbc.update("update jobs set heartbeat_at = now() - interval '1 hour'");
        repo.reap(30);
        assertEquals(0, repo.succeed(old));
        assertTrue(repo.claim("healthy", UUID.randomUUID()).isPresent());
    }
}
