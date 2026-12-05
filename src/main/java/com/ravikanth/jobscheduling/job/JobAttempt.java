package com.ravikanth.jobscheduling.job;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "job_attempts")
public class JobAttempt {

    public enum Status {
        RUNNING,
        SUCCEEDED,
        FAILED,
        ABANDONED
    }

    @Id
    private UUID id;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "worker_id")
    private UUID workerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "error_message")
    private String errorMessage;

    protected JobAttempt() {
    }

    public JobAttempt(
            UUID jobId,
            int attemptNumber,
            UUID workerId) {

        this.id = UUID.randomUUID();
        this.jobId = jobId;
        this.attemptNumber = attemptNumber;
        this.workerId = workerId;
        this.status = Status.RUNNING;
        this.startedAt = Instant.now();
    }

    public void markSucceeded() {

        if (this.status != Status.RUNNING) {
            throw new IllegalStateException(
                    "Only running attempts can succeed");
        }

        this.status = Status.SUCCEEDED;
        this.completedAt = Instant.now();
        this.errorMessage = null;
    }

    public void markFailed(String errorMessage) {

        if (this.status != Status.RUNNING) {
            throw new IllegalStateException(
                    "Only running attempts can fail");
        }

        this.status = Status.FAILED;
        this.completedAt = Instant.now();
        this.errorMessage = errorMessage;
    }


    public UUID getId() {
        return id;
    }

    public UUID getJobId() {
        return jobId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public UUID getWorkerId() {
        return workerId;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }


    public void markAbandoned(String errorMessage) {

        if (this.status != Status.RUNNING) {
            throw new IllegalStateException(
                    "Only running attempts can be abandoned");
        }

        this.status = Status.ABANDONED;
        this.completedAt = Instant.now();
        this.errorMessage = errorMessage;
    }
}