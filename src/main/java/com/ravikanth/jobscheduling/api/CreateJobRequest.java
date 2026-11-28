
package com.ravikanth.jobscheduling.api;

import java.util.Map;
import com.ravikanth.jobscheduling.job.JobPriority;
import com.ravikanth.jobscheduling.job.JobType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record CreateJobRequest(
        @NotNull JobType jobType,
        @NotNull Map<String, Object> payload,
        @NotNull JobPriority priority,
        @NotNull Instant scheduledAt,
        @NotNull @Min(1) @Max(10) Integer maxAttempts,
        String idempotencyKey
) {
}
