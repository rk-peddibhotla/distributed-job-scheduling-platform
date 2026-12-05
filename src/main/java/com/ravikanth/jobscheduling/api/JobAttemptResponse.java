package com.ravikanth.jobscheduling.api;

import com.ravikanth.jobscheduling.job.JobAttempt;

import java.time.Instant;
import java.util.UUID;

public record JobAttemptResponse(
        UUID id,
        int attemptNumber,
        UUID workerId,
        JobAttempt.Status status,
        Instant startedAt,
        Instant completedAt,
        String errorMessage
) {
    public static JobAttemptResponse from(JobAttempt attempt) {
        return new JobAttemptResponse(
                attempt.getId(),
                attempt.getAttemptNumber(),
                attempt.getWorkerId(),
                attempt.getStatus(),
                attempt.getStartedAt(),
                attempt.getCompletedAt(),
                attempt.getErrorMessage()
        );
    }
}
