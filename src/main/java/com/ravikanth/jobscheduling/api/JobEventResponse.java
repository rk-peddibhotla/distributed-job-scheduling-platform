
package com.ravikanth.jobscheduling.api;

import java.time.Instant;
import java.util.UUID;

public record JobEventResponse(
        Long eventId,
        UUID jobId,
        String eventType,
        UUID workerId,
        String workerName,
        Integer attemptNumber,
        String details,
        Instant occurredAt
) {
}
