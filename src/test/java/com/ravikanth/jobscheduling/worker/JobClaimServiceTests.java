
package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.Job;
import com.ravikanth.jobscheduling.job.JobAttempt;
import com.ravikanth.jobscheduling.job.JobAttemptRepository;
import com.ravikanth.jobscheduling.job.JobPriority;
import com.ravikanth.jobscheduling.job.JobRepository;
import com.ravikanth.jobscheduling.job.JobStatus;
import com.ravikanth.jobscheduling.job.JobType;
import com.ravikanth.jobscheduling.monitoring.JobEventRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobClaimServiceTests {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private JobAttemptRepository jobAttemptRepository;

    @Mock
    private JobEventRecorder jobEventRecorder;

    private JobClaimService jobClaimService;

    private UUID jobId;
    private UUID workerId;

    @BeforeEach
    void setUp() {
        jobClaimService = new JobClaimService(
                jobRepository,
                jobAttemptRepository,
                jobEventRecorder,
                60
        );

        jobId = UUID.randomUUID();
        workerId = UUID.randomUUID();
    }

    @Test
    void claimJobShouldClaimQueuedJobAndCreateAttempt() {

        Job job = new Job(
                jobId,
                JobType.REPORT_GENERATION,
                Map.of("reportName", "monthly-sales"),
                JobPriority.NORMAL,
                Instant.parse("2026-12-01T10:00:00Z"),
                3,
                null
        );

        jobRepository.save(job);

        // Move the job into QUEUED for this unit test.
        // The scheduler normally performs this transition.
        setJobStatusToQueued(job);

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        Optional<UUID> result =
                jobClaimService.claimJob(jobId, workerId);

        assertTrue(result.isPresent());
        assertEquals(JobStatus.RUNNING, job.getStatus());
        assertEquals(1, job.getAttemptCount());
        assertEquals(workerId, job.getLeaseOwner());
        assertNotNull(job.getLeaseToken());
        assertNotNull(job.getLeaseExpiresAt());

        verify(jobAttemptRepository).save(any(JobAttempt.class));
    }

    @Test
    void claimJobShouldIgnoreAlreadyRunningJob() {

        Job job = new Job(
                jobId,
                JobType.REPORT_GENERATION,
                Map.of("reportName", "monthly-sales"),
                JobPriority.NORMAL,
                Instant.parse("2026-12-01T10:00:00Z"),
                3,
                null
        );

        setJobStatusToQueued(job);

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        jobClaimService.claimJob(jobId, workerId);

        clearInvocations(jobAttemptRepository);

        Optional<UUID> duplicateResult =
                jobClaimService.claimJob(jobId, workerId);

        assertTrue(duplicateResult.isEmpty());

        verify(jobAttemptRepository, never())
                .save(any(JobAttempt.class));
    }

    @Test
    void claimJobShouldReturnEmptyWhenJobDoesNotExist() {

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.empty());

        Optional<UUID> result =
                jobClaimService.claimJob(jobId, workerId);

        assertTrue(result.isEmpty());

        verify(jobAttemptRepository, never())
                .save(any(JobAttempt.class));
    }

    private void setJobStatusToQueued(Job job) {
        // Job intentionally exposes state transitions through domain methods.
        // The scheduler normally changes SCHEDULED -> QUEUED.
        // For the unit test, use reflection only to establish the fixture state.
        try {
            var statusField = Job.class.getDeclaredField("status");
            statusField.setAccessible(true);
            statusField.set(job, JobStatus.QUEUED);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Unable to prepare test fixture", exception);
        }
    }
}
