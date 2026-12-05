
package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.Job;
import com.ravikanth.jobscheduling.job.JobAttempt;
import com.ravikanth.jobscheduling.job.JobAttemptRepository;
import com.ravikanth.jobscheduling.job.JobRepository;
import com.ravikanth.jobscheduling.job.JobStatus;
import com.ravikanth.jobscheduling.monitoring.JobEventRecorder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class JobCompletionService {

    private final JobRepository jobRepository;
    private final JobAttemptRepository jobAttemptRepository;
    private final JobEventRecorder jobEventRecorder;

    public JobCompletionService(
            JobRepository jobRepository,
            JobAttemptRepository jobAttemptRepository,
            JobEventRecorder jobEventRecorder) {

        this.jobRepository = jobRepository;
        this.jobAttemptRepository = jobAttemptRepository;
        this.jobEventRecorder = jobEventRecorder;
    }

    @Transactional
    public void completeSuccess(
            UUID jobId,
            UUID workerId,
            UUID leaseToken) {

        Job job = findOwnedJob(jobId, workerId, leaseToken);

        JobAttempt attempt = findRunningAttempt(
                jobId,
                job.getAttemptCount());

        attempt.markSucceeded();
        job.markSucceeded();

        jobEventRecorder.record(
                jobId,
                "JOB_SUCCEEDED",
                workerId,
                job.getAttemptCount(),
                "{}"
        );
    }

    @Transactional
    public JobStatus completeFailure(
            UUID jobId,
            UUID workerId,
            UUID leaseToken,
            Exception exception,
            long retryDelaySeconds) {

        Job job = findOwnedJob(jobId, workerId, leaseToken);

        JobAttempt attempt = findRunningAttempt(
                jobId,
                job.getAttemptCount());

        String errorMessage = exception.getMessage();

        if (errorMessage == null || errorMessage.isBlank()) {
            errorMessage = exception.getClass().getSimpleName();
        }

        attempt.markFailed(errorMessage);

        String eventType;

        if (job.getAttemptCount() < job.getMaxAttempts()) {

            Instant nextAttemptAt =
                    Instant.now().plusSeconds(retryDelaySeconds);

            job.markRetryWait(
                    errorMessage,
                    nextAttemptAt);

            eventType = "JOB_RETRY_SCHEDULED";

        } else {

            job.markFailed(errorMessage);

            eventType = "JOB_FAILED";
        }

        jobEventRecorder.record(
                jobId,
                eventType,
                workerId,
                job.getAttemptCount(),
                "{}"
        );

        return job.getStatus();
    }

    private Job findOwnedJob(
            UUID jobId,
            UUID workerId,
            UUID leaseToken) {

        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Job not found: " + jobId));

        if (job.getStatus() != JobStatus.RUNNING) {
            throw new IllegalStateException(
                    "Job is not running: " + jobId);
        }

        if (!workerId.equals(job.getLeaseOwner())) {
            throw new IllegalStateException(
                    "Worker does not own job: " + jobId);
        }

        if (!leaseToken.equals(job.getLeaseToken())) {
            throw new IllegalStateException(
                    "Lease token does not match for job: " + jobId);
        }

        return job;
    }

    private JobAttempt findRunningAttempt(
            UUID jobId,
            int attemptNumber) {

        return jobAttemptRepository
                .findByJobIdAndAttemptNumberAndStatus(
                        jobId,
                        attemptNumber,
                        JobAttempt.Status.RUNNING)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Running attempt not found for job: "
                                        + jobId
                                        + ", attempt: "
                                        + attemptNumber));
    }
}
