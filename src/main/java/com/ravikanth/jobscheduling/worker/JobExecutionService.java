
package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobStatus;
import com.ravikanth.jobscheduling.job.JobType;
import com.ravikanth.jobscheduling.messaging.JobExecutionMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class JobExecutionService {

    private static final Logger log =
            LoggerFactory.getLogger(JobExecutionService.class);

    private final JobClaimService jobClaimService;
    private final JobCompletionService jobCompletionService;
    private final JobHandlerDispatcher handlerDispatcher;
    private final long retryDelaySeconds;

    public JobExecutionService(
            JobClaimService jobClaimService,
            JobCompletionService jobCompletionService,
            JobHandlerDispatcher handlerDispatcher,
            @Value("${worker.job.retry-delay-seconds:10}")
            long retryDelaySeconds) {

        this.jobClaimService = jobClaimService;
        this.jobCompletionService = jobCompletionService;
        this.handlerDispatcher = handlerDispatcher;
        this.retryDelaySeconds = retryDelaySeconds;
    }

    public void execute(
            JobExecutionMessage message,
            UUID workerId) {

        UUID jobId = message.jobId();

        Optional<UUID> leaseToken =
                jobClaimService.claimJob(jobId, workerId);

        if (leaseToken.isEmpty()) {
            log.info(
                    "JOB_SKIPPED worker={} job={} reason=not_claimable",
                    workerId,
                    jobId
            );
            return;
        }

        UUID token = leaseToken.get();

        log.info(
                "JOB_STARTED worker={} job={} type={} priority={}",
                workerId,
                jobId,
                message.jobType(),
                message.priority()
        );

        try {
            JobType jobType =
                    JobType.valueOf(message.jobType());

            handlerDispatcher.execute(
                    jobType,
                    message.payload());

            jobCompletionService.completeSuccess(
                    jobId,
                    workerId,
                    token);

            log.info(
                    "JOB_SUCCEEDED worker={} job={}",
                    workerId,
                    jobId
            );

        } catch (Exception exception) {

            try {
                JobStatus resultingStatus =
                        jobCompletionService.completeFailure(
                                jobId,
                                workerId,
                                token,
                                exception,
                                retryDelaySeconds);

                if (resultingStatus == JobStatus.RETRY_WAIT) {
                    log.warn(
                            "JOB_RETRY_SCHEDULED worker={} job={} type={} error={}",
                            workerId,
                            jobId,
                            message.jobType(),
                            exception.getMessage()
                    );
                } else {
                    log.error(
                            "JOB_FAILED worker={} job={} type={} error={}",
                            workerId,
                            jobId,
                            message.jobType(),
                            exception.getMessage()
                    );
                }

            } catch (Exception completionException) {
                log.error(
                        "JOB_COMPLETION_ERROR worker={} job={} originalError={}",
                        workerId,
                        jobId,
                        exception.getMessage(),
                        completionException
                );

                throw completionException;
            }
        }
    }
}
