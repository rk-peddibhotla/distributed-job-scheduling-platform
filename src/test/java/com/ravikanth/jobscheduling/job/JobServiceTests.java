
package com.ravikanth.jobscheduling.job;

import com.ravikanth.jobscheduling.api.CreateJobRequest;
import com.ravikanth.jobscheduling.api.JobCreationResult;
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
class JobServiceTests {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private JobAttemptRepository jobAttemptRepository;

    @Mock
    private JobEventRecorder jobEventRecorder;

    private JobService jobService;

    private CreateJobRequest request;

    @BeforeEach
    void setUp() {
        jobService = new JobService(
                jobRepository,
                jobAttemptRepository,
                jobEventRecorder
        );

        request = new CreateJobRequest(
                JobType.REPORT_GENERATION,
                Map.of("reportName", "monthly-sales"),
                JobPriority.NORMAL,
                Instant.parse("2026-12-01T10:00:00Z"),
                3,
                "test-idempotency-key"
        );
    }

    @Test
    void createJobShouldCreateNewJobWhenIdempotencyKeyDoesNotExist() {
        when(jobRepository.findByIdempotencyKey("test-idempotency-key"))
                .thenReturn(Optional.empty());

        when(jobRepository.saveAndFlush(any(Job.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobCreationResult result = jobService.createJob(request);

        assertTrue(result.created());
        assertEquals(JobStatus.SCHEDULED, result.job().status());
        assertEquals(
                "test-idempotency-key",
                result.job().idempotencyKey()
        );

        verify(jobRepository).saveAndFlush(any(Job.class));

        verify(jobEventRecorder).record(
                any(UUID.class),
                eq("JOB_SUBMITTED"),
                isNull(),
                isNull(),
                eq("{}")
        );
    }

    @Test
    void createJobShouldReturnExistingJobForIdenticalRequest() {
        UUID existingId = UUID.randomUUID();

        Job existingJob = new Job(
                existingId,
                request.jobType(),
                request.payload(),
                request.priority(),
                request.scheduledAt(),
                request.maxAttempts(),
                request.idempotencyKey()
        );

        when(jobRepository.findByIdempotencyKey("test-idempotency-key"))
                .thenReturn(Optional.of(existingJob));

        JobCreationResult result = jobService.createJob(request);

        assertFalse(result.created());
        assertEquals(existingId, result.job().id());

        verify(jobRepository, never()).saveAndFlush(any(Job.class));
        verifyNoInteractions(jobEventRecorder);
    }

    @Test
    void createJobShouldRejectSameKeyWithDifferentPayload() {
        Job existingJob = new Job(
                UUID.randomUUID(),
                request.jobType(),
                Map.of("reportName", "monthly-sales"),
                request.priority(),
                request.scheduledAt(),
                request.maxAttempts(),
                request.idempotencyKey()
        );

        CreateJobRequest conflictingRequest = new CreateJobRequest(
                request.jobType(),
                Map.of("reportName", "different-report"),
                request.priority(),
                request.scheduledAt(),
                request.maxAttempts(),
                request.idempotencyKey()
        );

        when(jobRepository.findByIdempotencyKey("test-idempotency-key"))
                .thenReturn(Optional.of(existingJob));

        assertThrows(
                IdempotencyConflictException.class,
                () -> jobService.createJob(conflictingRequest)
        );

        verify(jobRepository, never()).saveAndFlush(any(Job.class));
        verifyNoInteractions(jobEventRecorder);
    }
}
