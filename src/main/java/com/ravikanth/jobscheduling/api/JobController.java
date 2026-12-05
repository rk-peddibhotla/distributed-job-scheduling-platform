package com.ravikanth.jobscheduling.api;

import com.ravikanth.jobscheduling.job.JobService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Profile("control-plane")
@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @PostMapping
    public ResponseEntity<JobResponse> createJob(
            @Valid @RequestBody CreateJobRequest request
    ) {
        JobCreationResult result = jobService.createJob(request);

        HttpStatus status = result.created()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity.status(status).body(result.job());
    }

    @GetMapping
    public JobPageResponse getJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        return jobService.getJobs(page, size);
    }

    @GetMapping("/summary")
    public JobSummaryResponse getJobSummary() {
        return jobService.getJobSummary();
    }

    @GetMapping("/{id}")
    public JobResponse getJobById(@PathVariable UUID id) {
        try {
            return jobService.getJobById(id);
        } catch (jakarta.persistence.EntityNotFoundException exception) {
            throw new ResponseStatusException(
                    NOT_FOUND,
                    exception.getMessage()
            );
        }
    }

    @GetMapping("/{id}/attempts")
    public List<JobAttemptResponse> getJobAttempts(@PathVariable UUID id) {
        try {
            return jobService.getJobAttempts(id);
        } catch (jakarta.persistence.EntityNotFoundException exception) {
            throw new ResponseStatusException(
                    NOT_FOUND,
                    exception.getMessage()
            );
        }
    }
}