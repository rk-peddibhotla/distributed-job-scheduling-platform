package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;
import com.ravikanth.jobscheduling.messaging.JobExecutionMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobExecutionTests {

    @Mock
    private JobClaimService jobClaimService;

    @Mock
    private JobCompletionService jobCompletionService;

    @Mock
    private JobHandlerDispatcher handlerDispatcher;

    private JobExecutionService jobExecutionService;

    @BeforeEach
    void setUp() {
        jobExecutionService = new JobExecutionService(
                jobClaimService,
                jobCompletionService,
                handlerDispatcher,
                10L);
    }

    @Test
    void executesJobAndMarksSuccess() throws Exception {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        JobExecutionMessage message =
                new JobExecutionMessage(
                        jobId,
                        JobType.REPORT_GENERATION.name(),
                        Map.of("reportName", "daily-report"),
                        "NORMAL");

        when(jobClaimService.claimJob(jobId, workerId))
                .thenReturn(Optional.of(leaseToken));

        jobExecutionService.execute(message, workerId);

        verify(handlerDispatcher)
                .execute(
                        JobType.REPORT_GENERATION,
                        message.payload());

        verify(jobCompletionService)
                .completeSuccess(
                        jobId,
                        workerId,
                        leaseToken);

        verify(jobCompletionService, never())
                .completeFailure(
                        any(),
                        any(),
                        any(),
                        any(),
                        anyLong());
    }

    @Test
    void failedHandlerMarksJobForFailureOrRetry() throws Exception {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        JobExecutionMessage message =
                new JobExecutionMessage(
                        jobId,
                        JobType.FILE_PROCESSING.name(),
                        Map.of("fileName", "input.csv"),
                        "HIGH");

        RuntimeException exception =
                new RuntimeException("Processing failed");

        when(jobClaimService.claimJob(jobId, workerId))
                .thenReturn(Optional.of(leaseToken));

        doThrow(exception)
                .when(handlerDispatcher)
                .execute(
                        JobType.FILE_PROCESSING,
                        message.payload());

        jobExecutionService.execute(message, workerId);

        verify(jobCompletionService)
                .completeFailure(
                        jobId,
                        workerId,
                        leaseToken,
                        exception,
                        10L);

        verify(jobCompletionService, never())
                .completeSuccess(
                        any(),
                        any(),
                        any());
    }

    @Test
    void ignoresMessageWhenJobCannotBeClaimed() {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();

        JobExecutionMessage message =
                new JobExecutionMessage(
                        jobId,
                        JobType.REPORT_GENERATION.name(),
                        Map.of(),
                        "NORMAL");

        when(jobClaimService.claimJob(jobId, workerId))
                .thenReturn(Optional.empty());

        jobExecutionService.execute(message, workerId);

        verifyNoInteractions(
                handlerDispatcher,
                jobCompletionService);
    }

    @Test
    void convertsJobTypeStringBeforeDispatch() throws Exception {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        JobExecutionMessage message =
                new JobExecutionMessage(
                        jobId,
                        "WEBHOOK_DELIVERY",
                        Map.of(
                                "destination",
                                "http://example.local/webhook"),
                        "LOW");

        when(jobClaimService.claimJob(jobId, workerId))
                .thenReturn(Optional.of(leaseToken));

        jobExecutionService.execute(message, workerId);

        verify(handlerDispatcher)
                .execute(
                        JobType.WEBHOOK_DELIVERY,
                        message.payload());

        verify(jobCompletionService)
                .completeSuccess(
                        jobId,
                        workerId,
                        leaseToken);
    }

    @Test
    void handlerFailureDoesNotEscapeExecutionService() throws Exception {

        UUID jobId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        JobExecutionMessage message =
                new JobExecutionMessage(
                        jobId,
                        JobType.REPORT_GENERATION.name(),
                        Map.of(),
                        "NORMAL");

        RuntimeException exception =
                new RuntimeException("Handler failed");

        when(jobClaimService.claimJob(jobId, workerId))
                .thenReturn(Optional.of(leaseToken));

        doThrow(exception)
                .when(handlerDispatcher)
                .execute(
                        JobType.REPORT_GENERATION,
                        message.payload());

        jobExecutionService.execute(message, workerId);

        verify(jobCompletionService)
                .completeFailure(
                        jobId,
                        workerId,
                        leaseToken,
                        exception,
                        10L);
    }
}