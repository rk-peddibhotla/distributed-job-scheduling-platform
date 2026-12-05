package com.ravikanth.jobscheduling.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Profile("control-plane")
@Component
public class JobScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(JobScheduler.class);

    private static final int BATCH_SIZE = 10;

    private final JobRepository jobRepository;

    public JobScheduler(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Scheduled(fixedDelayString = "${jobs.scheduler.fixed-delay-ms:5000}")
    @Transactional
    public void enqueueDueJobs() {
        int queuedCount = jobRepository.enqueueDueJobs(
                Instant.now(),
                BATCH_SIZE
        );

        if (queuedCount > 0) {
            log.info("JOBS_QUEUED count={}", queuedCount);
        }
    }
}