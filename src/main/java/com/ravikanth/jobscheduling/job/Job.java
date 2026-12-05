package com.ravikanth.jobscheduling.job;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "jobs")
public class Job {

    @Id
    private UUID id;

    @Column(name = "job_type", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    private JobType jobType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private JobPriority priority;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private JobStatus status;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "idempotency_key", length = 100, unique = true)
    private String idempotencyKey;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "lease_owner")
    private UUID leaseOwner;

    @Column(name = "lease_token")
    private UUID leaseToken;

    @Column(name = "lease_expires_at")
    private Instant leaseExpiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected Job() {
    }

    public Job(
            UUID id,
            JobType jobType,
            Map<String, Object> payload,
            JobPriority priority,
            Instant scheduledAt,
            int maxAttempts,
            String idempotencyKey
    ) {
        this.id = id;
        this.jobType = jobType;
        this.payload = payload;
        this.priority = priority;
        this.status = JobStatus.SCHEDULED;
        this.scheduledAt = scheduledAt;
        this.maxAttempts = maxAttempts;
        this.attemptCount = 0;
        this.idempotencyKey = idempotencyKey;

        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void claim(
            UUID workerId,
            UUID newLeaseToken,
            Instant leaseExpiry
    ) {
        if (this.status != JobStatus.QUEUED) {
            throw new IllegalStateException(
                    "Only queued jobs can be claimed"
            );
        }

        this.status = JobStatus.RUNNING;
        this.attemptCount++;
        this.leaseOwner = workerId;
        this.leaseToken = newLeaseToken;
        this.leaseExpiresAt = leaseExpiry;
        this.updatedAt = Instant.now();
        this.lastError = null;
    }

    public void markSucceeded() {
        if (this.status != JobStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running jobs can succeed"
            );
        }

        Instant now = Instant.now();

        this.status = JobStatus.SUCCEEDED;
        this.leaseOwner = null;
        this.leaseToken = null;
        this.leaseExpiresAt = null;
        this.nextAttemptAt = null;
        this.finishedAt = now;
        this.updatedAt = now;
        this.lastError = null;
    }

    public void markRetryWait(
            String errorMessage,
            Instant nextAttemptAt
    ) {
        if (this.status != JobStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running jobs can enter retry wait"
            );
        }

        if (this.attemptCount >= this.maxAttempts) {
            throw new IllegalStateException(
                    "Maximum attempts already reached"
            );
        }

        this.status = JobStatus.RETRY_WAIT;
        this.nextAttemptAt = nextAttemptAt;
        this.lastError = errorMessage;
        this.leaseOwner = null;
        this.leaseToken = null;
        this.leaseExpiresAt = null;
        this.finishedAt = null;
        this.updatedAt = Instant.now();
    }

    public void markFailed(String errorMessage) {
        if (this.status != JobStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running jobs can fail"
            );
        }

        Instant now = Instant.now();

        this.status = JobStatus.FAILED;
        this.leaseOwner = null;
        this.leaseToken = null;
        this.leaseExpiresAt = null;
        this.finishedAt = now;
        this.updatedAt = now;
        this.lastError = errorMessage;
        this.nextAttemptAt = null;
    }

    public UUID getId() {
        return id;
    }

    public JobType getJobType() {
        return jobType;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public JobPriority getPriority() {
        return priority;
    }

    public JobStatus getStatus() {
        return status;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public UUID getLeaseOwner() {
        return leaseOwner;
    }

    public UUID getLeaseToken() {
        return leaseToken;
    }

    public Instant getLeaseExpiresAt() {
        return leaseExpiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }


    public void requeueAfterLeaseExpiry() {

        if (this.status != JobStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running jobs can be recovered");
        }

        this.status = JobStatus.QUEUED;
        this.leaseOwner = null;
        this.leaseToken = null;
        this.leaseExpiresAt = null;
        this.nextAttemptAt = null;
        this.lastError = "Worker lease expired before job completion";
        this.finishedAt = null;
        this.updatedAt = Instant.now();
    }












}