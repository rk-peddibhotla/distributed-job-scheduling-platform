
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

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobCompletionServiceTests {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private JobAttemptRepository jobAttemptRepository;

    @Mock
    private JobEventRecorder jobEventRecorder;

    private JobCompletionService jobCompletionService;

    @BeforeEach
    void setUp() {
        jobCompletionService = new JobCompletionService(
                jobRepository,
                jobAttemptRepository,
                jobEventRecorder
        );
    }

    @Test
    void completesSuccessfulJobAndAttempt() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                workerId,
                leaseToken,
                1,
                3);

        JobAttempt attempt =
                new JobAttempt(
                        jobId,
                        1,
                        workerId);

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        when(jobAttemptRepository
                .findByJobIdAndAttemptNumberAndStatus(
                        jobId,
                        1,
                        JobAttempt.Status.RUNNING))
                .thenReturn(Optional.of(attempt));

        jobCompletionService.completeSuccess(
                jobId,
                workerId,
                leaseToken);

        assertEquals(
                JobStatus.SUCCEEDED,
                job.getStatus());

        assertEquals(
                JobAttempt.Status.SUCCEEDED,
                attempt.getStatus());

        assertNull(job.getLeaseOwner());
        assertNull(job.getLeaseToken());
        assertNull(job.getLeaseExpiresAt());
        assertNull(job.getLastError());
        assertNotNull(job.getFinishedAt());
        assertNotNull(attempt.getCompletedAt());
    }

    @Test
    void movesFailedJobToRetryWaitWhenAttemptsRemain() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                workerId,
                leaseToken,
                1,
                3);

        JobAttempt attempt =
                new JobAttempt(
                        jobId,
                        1,
                        workerId);

        RuntimeException exception =
                new RuntimeException("Temporary processing failure");

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        when(jobAttemptRepository
                .findByJobIdAndAttemptNumberAndStatus(
                        jobId,
                        1,
                        JobAttempt.Status.RUNNING))
                .thenReturn(Optional.of(attempt));

        jobCompletionService.completeFailure(
                jobId,
                workerId,
                leaseToken,
                exception,
                10L);

        assertEquals(
                JobStatus.RETRY_WAIT,
                job.getStatus());

        assertEquals(
                JobAttempt.Status.FAILED,
                attempt.getStatus());

        assertEquals(
                "Temporary processing failure",
                job.getLastError());

        assertEquals(
                "Temporary processing failure",
                attempt.getErrorMessage());

        assertNotNull(job.getNextAttemptAt());

        assertTrue(
                job.getNextAttemptAt().isAfter(Instant.now()));

        assertNull(job.getLeaseOwner());
        assertNull(job.getLeaseToken());
        assertNull(job.getLeaseExpiresAt());

        assertNull(job.getFinishedAt());
    }

    @Test
    void movesFailedJobToFailedWhenMaximumAttemptsReached() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                workerId,
                leaseToken,
                3,
                3);

        JobAttempt attempt =
                new JobAttempt(
                        jobId,
                        3,
                        workerId);

        RuntimeException exception =
                new RuntimeException("Permanent processing failure");

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        when(jobAttemptRepository
                .findByJobIdAndAttemptNumberAndStatus(
                        jobId,
                        3,
                        JobAttempt.Status.RUNNING))
                .thenReturn(Optional.of(attempt));

        jobCompletionService.completeFailure(
                jobId,
                workerId,
                leaseToken,
                exception,
                10L);

        assertEquals(
                JobStatus.FAILED,
                job.getStatus());

        assertEquals(
                JobAttempt.Status.FAILED,
                attempt.getStatus());

        assertEquals(
                "Permanent processing failure",
                job.getLastError());

        assertEquals(
                "Permanent processing failure",
                attempt.getErrorMessage());

        assertNotNull(job.getFinishedAt());
        assertNull(job.getNextAttemptAt());

        assertNull(job.getLeaseOwner());
        assertNull(job.getLeaseToken());
        assertNull(job.getLeaseExpiresAt());
    }

    @Test
    void rejectsCompletionWhenWorkerDoesNotOwnJob() {

        UUID jobId = UUID.randomUUID();
        UUID actualWorkerId = UUID.randomUUID();
        UUID wrongWorkerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                actualWorkerId,
                leaseToken,
                1,
                3);

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> jobCompletionService.completeSuccess(
                                jobId,
                                wrongWorkerId,
                                leaseToken));

        assertEquals(
                "Worker does not own job: " + jobId,
                exception.getMessage());

        verifyNoInteractions(jobAttemptRepository);
    }

    @Test
    void rejectsCompletionWhenLeaseTokenDoesNotMatch() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID actualLeaseToken = UUID.randomUUID();
        UUID wrongLeaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                workerId,
                actualLeaseToken,
                1,
                3);

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> jobCompletionService.completeSuccess(
                                jobId,
                                workerId,
                                wrongLeaseToken));

        assertEquals(
                "Lease token does not match for job: " + jobId,
                exception.getMessage());

        verifyNoInteractions(jobAttemptRepository);
    }

    @Test
    void rejectsCompletionWhenJobIsNotRunning() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                workerId,
                leaseToken,
                1,
                3);

        setField(
                job,
                "status",
                JobStatus.SUCCEEDED);

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> jobCompletionService.completeSuccess(
                                jobId,
                                workerId,
                                leaseToken));

        assertEquals(
                "Job is not running: " + jobId,
                exception.getMessage());

        verifyNoInteractions(jobAttemptRepository);
    }

    @Test
    void usesExceptionClassNameWhenExceptionHasNoMessage() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        Job job = createRunningJob(
                jobId,
                workerId,
                leaseToken,
                1,
                3);

        JobAttempt attempt =
                new JobAttempt(
                        jobId,
                        1,
                        workerId);

        RuntimeException exception =
                new RuntimeException();

        when(jobRepository.findByIdForUpdate(jobId))
                .thenReturn(Optional.of(job));

        when(jobAttemptRepository
                .findByJobIdAndAttemptNumberAndStatus(
                        jobId,
                        1,
                        JobAttempt.Status.RUNNING))
                .thenReturn(Optional.of(attempt));

        jobCompletionService.completeFailure(
                jobId,
                workerId,
                leaseToken,
                exception,
                10L);

        assertEquals(
                "RuntimeException",
                job.getLastError());

        assertEquals(
                "RuntimeException",
                attempt.getErrorMessage());

        assertEquals(
                JobStatus.RETRY_WAIT,
                job.getStatus());
    }

    private Job createRunningJob(
            UUID jobId,
            UUID workerId,
            UUID leaseToken,
            int attemptCount,
            int maxAttempts) {

        Job job = new Job(
                jobId,
                JobType.REPORT_GENERATION,
                Map.of("reportName", "test"),
                JobPriority.NORMAL,
                Instant.now(),
                maxAttempts,
                null);

        setField(
                job,
                "status",
                JobStatus.RUNNING);

        setField(
                job,
                "attemptCount",
                attemptCount);

        setField(
                job,
                "leaseOwner",
                workerId);

        setField(
                job,
                "leaseToken",
                leaseToken);

        setField(
                job,
                "leaseExpiresAt",
                Instant.now().plusSeconds(60));

        return job;
    }

    private void setField(
            Object target,
            String fieldName,
            Object value) {

        try {
            Field field =
                    target.getClass()
                            .getDeclaredField(fieldName);

            field.setAccessible(true);
            field.set(target, value);

        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "Unable to set field: " + fieldName,
                    exception);
        }
    }
}
