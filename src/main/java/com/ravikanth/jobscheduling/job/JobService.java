
package com.ravikanth.jobscheduling.job;

import com.ravikanth.jobscheduling.api.CreateJobRequest;
import com.ravikanth.jobscheduling.api.JobCreationResult;
import com.ravikanth.jobscheduling.api.JobPageResponse;
import com.ravikanth.jobscheduling.api.JobResponse;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class JobService {

    private final JobRepository jobRepository;

    public JobService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Transactional
    public JobCreationResult createJob(CreateJobRequest request) {

        if (request.idempotencyKey() != null) {
            var existingJob = jobRepository.findByIdempotencyKey(
                    request.idempotencyKey()
            );

            if (existingJob.isPresent()) {
                Job job = existingJob.get();

                boolean sameRequest =
                        job.getJobType() == request.jobType()
                        && job.getPayload().equals(request.payload())
                        && job.getPriority() == request.priority()
                        && job.getScheduledAt().equals(
                                request.scheduledAt().truncatedTo(ChronoUnit.MICROS)
                        )
                        && job.getMaxAttempts() == request.maxAttempts();

                if (!sameRequest) {
                    throw new IdempotencyConflictException(
                            "Idempotency key already exists with different job details"
                    );
                }

                return new JobCreationResult(
                        JobResponse.from(job),
                        false
                );
            }
        }

        Job job = new Job(
                UUID.randomUUID(),
                request.jobType(),
                request.payload(),
                request.priority(),
                request.scheduledAt(),
                request.maxAttempts(),
                request.idempotencyKey()
        );

        Job savedJob = jobRepository.save(job);

        return new JobCreationResult(
                JobResponse.from(savedJob),
                true
        );
    }

    @Transactional(readOnly = true)
    public JobPageResponse getJobs(int page, int size) {

        Page<Job> jobPage = jobRepository.findAll(
                PageRequest.of(
                        page,
                        size,
                        Sort.by(Sort.Direction.DESC, "createdAt")
                )
        );

        return new JobPageResponse(
                jobPage.getContent()
                        .stream()
                        .map(JobResponse::from)
                        .toList(),
                jobPage.getNumber(),
                jobPage.getSize(),
                jobPage.getTotalElements(),
                jobPage.getTotalPages(),
                jobPage.isFirst(),
                jobPage.isLast()
        );
    }

    @Transactional(readOnly = true)
    public JobResponse getJobById(UUID id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Job not found: " + id)
                );

        return JobResponse.from(job);
    }
}
