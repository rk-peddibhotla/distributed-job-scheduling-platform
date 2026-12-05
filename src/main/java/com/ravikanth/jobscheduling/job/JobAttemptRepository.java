package com.ravikanth.jobscheduling.job;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobAttemptRepository
        extends JpaRepository<JobAttempt, UUID> {

    Optional<JobAttempt> findByJobIdAndAttemptNumberAndStatus(
            UUID jobId,
            int attemptNumber,
            JobAttempt.Status status
    );

    List<JobAttempt> findByJobIdOrderByAttemptNumberAsc(UUID jobId);
}