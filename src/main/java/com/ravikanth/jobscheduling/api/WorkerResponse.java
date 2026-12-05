package com.ravikanth.jobscheduling.api;

import com.ravikanth.jobscheduling.worker.Worker;

import java.time.Instant;
import java.util.UUID;

public record WorkerResponse(
        UUID id,
        String workerName,
        boolean online,
        Instant lastHeartbeat,
        Instant startedAt
) {
    public static WorkerResponse from(
            Worker worker,
            Instant now,
            long heartbeatTimeoutSeconds
    ) {
        boolean online = worker.getLastHeartbeat()
                .plusSeconds(heartbeatTimeoutSeconds)
                .isAfter(now);

        return new WorkerResponse(
                worker.getId(),
                worker.getWorkerName(),
                online,
                worker.getLastHeartbeat(),
                worker.getStartedAt()
        );
    }
}
