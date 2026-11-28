package com.ravikanth.jobscheduling.api;

import com.ravikanth.jobscheduling.job.Job;
import com.ravikanth.jobscheduling.job.JobPriority;
import com.ravikanth.jobscheduling.job.JobStatus;
import com.ravikanth.jobscheduling.job.JobType;

import java.time.Instant;
import java.util.UUID;

public record JobResponse(
        UUID id,
        JobType jobType,
        JobPriority priority,
        JobStatus status,
        Instant scheduledAt,
        int maxAttempts,
        int attemptCount,
        String idempotencyKey,
        Instant createdAt
) {
    public static JobResponse from(Job job) {
        return new JobResponse(
                job.getId(),
                job.getJobType(),
                job.getPriority(),
                job.getStatus(),
                job.getScheduledAt(),
                job.getMaxAttempts(),
                job.getAttemptCount(),
                job.getIdempotencyKey(),
                job.getCreatedAt()
        );
    }
}