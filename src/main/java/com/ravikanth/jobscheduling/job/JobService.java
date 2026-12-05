
package com.ravikanth.jobscheduling.job;

import com.ravikanth.jobscheduling.api.CreateJobRequest;
import com.ravikanth.jobscheduling.api.JobAttemptResponse;
import com.ravikanth.jobscheduling.api.JobCreationResult;
import com.ravikanth.jobscheduling.api.JobPageResponse;
import com.ravikanth.jobscheduling.api.JobResponse;
import com.ravikanth.jobscheduling.api.JobSummaryResponse;
import com.ravikanth.jobscheduling.monitoring.JobEventRecorder;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final JobAttemptRepository jobAttemptRepository;
    private final JobEventRecorder jobEventRecorder;

    public JobService(
            JobRepository jobRepository,
            JobAttemptRepository jobAttemptRepository,
            JobEventRecorder jobEventRecorder
    ) {
        this.jobRepository = jobRepository;
        this.jobAttemptRepository = jobAttemptRepository;
        this.jobEventRecorder = jobEventRecorder;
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

        Job savedJob = jobRepository.saveAndFlush(job);

        jobEventRecorder.record(
                savedJob.getId(),
                "JOB_SUBMITTED",
                null,
                null,
                "{}"
        );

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

    @Transactional(readOnly = true)
    public List<JobAttemptResponse> getJobAttempts(UUID jobId) {

        if (!jobRepository.existsById(jobId)) {
            throw new EntityNotFoundException(
                    "Job not found: " + jobId
            );
        }

        return jobAttemptRepository
                .findByJobIdOrderByAttemptNumberAsc(jobId)
                .stream()
                .map(JobAttemptResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobSummaryResponse getJobSummary() {

        Map<JobStatus, Long> counts = new EnumMap<>(JobStatus.class);

        for (JobStatus status : JobStatus.values()) {
            counts.put(status, 0L);
        }

        for (Object[] row : jobRepository.countJobsByStatus()) {
            JobStatus status = (JobStatus) row[0];
            Long count = (Long) row[1];

            counts.put(status, count);
        }

        return new JobSummaryResponse(counts);
    }
}
