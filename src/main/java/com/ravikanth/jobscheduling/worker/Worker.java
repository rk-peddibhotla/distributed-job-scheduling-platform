package com.ravikanth.jobscheduling.worker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workers")
public class Worker {

    @Id
    private UUID id;

    @Column(name = "worker_name", nullable = false, length = 100)
    private String workerName;

    @Column(name = "last_heartbeat", nullable = false)
    private Instant lastHeartbeat;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Worker() {
    }

    public Worker(UUID id, String workerName) {
        this.id = id;
        this.workerName = workerName;
        this.startedAt = Instant.now();
        this.lastHeartbeat = this.startedAt;
        this.createdAt = this.startedAt;
    }

    public void updateHeartbeat(Instant heartbeatTime) {
        this.lastHeartbeat = heartbeatTime;
    }

    public UUID getId() {
        return id;
    }

    public String getWorkerName() {
        return workerName;
    }

    public Instant getLastHeartbeat() {
        return lastHeartbeat;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}