package com.example.jobs;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "jobs")
public class Job {
    public enum Status { PENDING, RUNNING, WAITING_APPROVAL, SUCCEEDED, FAILED, DEAD, CANCELLED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String type;
    @JdbcTypeCode(SqlTypes.JSON) public JsonNode payload;
    public int priority;
    @Enumerated(EnumType.STRING) public Status status = Status.PENDING;
    public int attempts;
    @Column(name = "max_attempts") public int maxAttempts = 5;
    @Column(name = "run_at", updatable = false) public Instant runAt = Instant.now().minusSeconds(1);
    @Column(name = "user_id") public Long userId;
    @Column(name = "idempotency_key") public String idempotencyKey;
    @Generated @Column(name = "created_at", insertable = false, updatable = false) public Instant createdAt;
    @Column(name = "started_at") public Instant startedAt;
    @Column(name = "finished_at") public Instant finishedAt;
    @Column(name = "heartbeat_at") public Instant heartbeatAt;
    @Column(name = "worker_id") public String workerId;
    @JsonIgnore @Column(name = "claim_token") public UUID claimToken;
    @Column(name = "last_error") public String lastError;
}
