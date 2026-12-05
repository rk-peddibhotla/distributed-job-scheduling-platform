package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Profile("control-plane")
@Service
public class JobRecoveryService {

    private final JobRepository jobRepository;
    private final int batchSize;

    public JobRecoveryService(
            JobRepository jobRepository,
            @Value("${jobs.recovery.batch-size:20}") int batchSize) {

        this.jobRepository = jobRepository;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString =
                    "${jobs.recovery.fixed-delay-ms:5000}")
    @Transactional
    public void recoverExpiredJobs() {

        jobRepository.recoverExpiredJobs(
                Instant.now(),
                batchSize);
    }
}