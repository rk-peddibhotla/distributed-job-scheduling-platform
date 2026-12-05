
package com.ravikanth.jobscheduling.outbox;

import com.ravikanth.jobscheduling.messaging.RabbitMQConfig;
import com.ravikanth.jobscheduling.monitoring.JobEventRecorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Profile("control-plane")
@Component
public class JobOutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(JobOutboxPublisher.class);

    private static final int CONFIRM_TIMEOUT_SECONDS = 5;

    private final JobOutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final JobEventRecorder jobEventRecorder;

    public JobOutboxPublisher(
            JobOutboxRepository outboxRepository,
            RabbitTemplate rabbitTemplate,
            JobEventRecorder jobEventRecorder) {

        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.jobEventRecorder = jobEventRecorder;
    }

    @Scheduled(fixedDelayString = "${jobs.outbox.publisher.fixed-delay-ms:1000}")
    @Transactional
    public void publishPendingEvents() {

        var pendingEvents = outboxRepository
                .findTop50ByStatusOrderByCreatedAtAsc(
                        JobOutbox.Status.PENDING
                );

        for (JobOutbox event : pendingEvents) {
            try {
                publishEvent(event);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                log.warn("OUTBOX_PUBLISH_INTERRUPTED");
                return;
            } catch (Exception exception) {
                String errorMessage = exception.getMessage() != null
                        ? exception.getMessage()
                        : exception.getClass().getSimpleName();

                event.recordPublishFailure(errorMessage);

                log.error(
                        "OUTBOX_PUBLISH_FAILED event={} job={} error={}",
                        event.getEventKey(),
                        event.getJobId(),
                        errorMessage
                );
            }
        }
    }

    private void publishEvent(JobOutbox event)
            throws Exception {

        CorrelationData correlationData =
                new CorrelationData(event.getEventKey());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.JOBS_EXCHANGE,
                RabbitMQConfig.JOBS_ROUTING_KEY,
                event.getPayload(),
                correlationData
        );

        var confirm = correlationData.getFuture().get(
                CONFIRM_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
        );

        if (!confirm.isAck()) {
            throw new IllegalStateException(
                    "RabbitMQ rejected message: " + confirm.getReason()
            );
        }

        var returned = correlationData.getReturned();

        if (returned != null) {
            throw new IllegalStateException(
                    "Message was returned by RabbitMQ: "
                            + returned.getReplyText()
            );
        }

        event.markPublished(Instant.now());

        jobEventRecorder.record(
                event.getJobId(),
                "MESSAGE_PUBLISHED",
                null,
                null,
                "{}"
        );

        log.debug(
                "OUTBOX_PUBLISHED event={} job={}",
                event.getEventKey(),
                event.getJobId()
        );
    }
}
