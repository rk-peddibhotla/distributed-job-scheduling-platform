
package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.messaging.JobExecutionMessage;
import com.ravikanth.jobscheduling.messaging.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Profile("worker")
@Component
public class JobMessageListener {

    private static final Logger log =
            LoggerFactory.getLogger(JobMessageListener.class);

    private final JobExecutionService jobExecutionService;
    private final WorkerRuntime workerRuntime;

    public JobMessageListener(
            JobExecutionService jobExecutionService,
            WorkerRuntime workerRuntime) {

        this.jobExecutionService = jobExecutionService;
        this.workerRuntime = workerRuntime;
    }

    @RabbitListener(queues = RabbitMQConfig.JOBS_QUEUE)
    public void handle(JobExecutionMessage message) {

        UUID workerId = workerRuntime.getWorkerId();

        try {
            jobExecutionService.execute(message, workerId);

        } catch (Exception exception) {
            log.error(
                    "MESSAGE_PROCESSING_ERROR worker={} job={}",
                    workerId,
                    message.jobId(),
                    exception
            );

            throw exception;
        }
    }
}
