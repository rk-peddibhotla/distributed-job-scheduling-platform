
package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.Job;
import com.ravikanth.jobscheduling.job.JobAttempt;
import com.ravikanth.jobscheduling.job.JobAttemptRepository;
import com.ravikanth.jobscheduling.job.JobRepository;
import com.ravikanth.jobscheduling.job.JobStatus;
import com.ravikanth.jobscheduling.monitoring.JobEventRecorder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class JobClaimService {

    private final JobRepository jobRepository;
    private final JobAttemptRepository jobAttemptRepository;
    private final JobEventRecorder jobEventRecorder;
    private final long leaseDurationSeconds;

    public JobClaimService(
            JobRepository jobRepository,
            JobAttemptRepository jobAttemptRepository,
            JobEventRecorder jobEventRecorder,
            @Value("${worker.job.lease-duration-seconds:60}")
            long leaseDurationSeconds
    ) {
        this.jobRepository = jobRepository;
        this.jobAttemptRepository = jobAttemptRepository;
        this.jobEventRecorder = jobEventRecorder;
        this.leaseDurationSeconds = leaseDurationSeconds;
    }

    @Transactional
    public Optional<UUID> claimJob(UUID jobId, UUID workerId) {

        Optional<Job> optionalJob =
                jobRepository.findByIdForUpdate(jobId);

        if (optionalJob.isEmpty()) {
            return Optional.empty();
        }

        Job job = optionalJob.get();

        if (job.getStatus() != JobStatus.QUEUED) {
            return Optional.empty();
        }

        UUID leaseToken = UUID.randomUUID();

        Instant now = Instant.now();
        Instant leaseExpiry =
                now.plusSeconds(leaseDurationSeconds);

        job.claim(workerId, leaseToken, leaseExpiry);

        JobAttempt attempt = new JobAttempt(
                job.getId(),
                job.getAttemptCount(),
                workerId
        );

        jobAttemptRepository.save(attempt);

        jobEventRecorder.record(
                job.getId(),
                "JOB_CLAIMED",
                workerId,
                job.getAttemptCount(),
                "{}"
        );

        return Optional.of(leaseToken);
    }
}
