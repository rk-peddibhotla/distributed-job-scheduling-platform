package com.ravikanth.jobscheduling.messaging;

import java.util.Map;
import java.util.UUID;

public record JobExecutionMessage(
        UUID jobId,
        String jobType,
        Map<String, Object> payload,
        String priority
) {
}