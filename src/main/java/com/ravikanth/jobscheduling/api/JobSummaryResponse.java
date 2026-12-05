package com.ravikanth.jobscheduling.api;

import com.ravikanth.jobscheduling.job.JobStatus;

import java.util.Map;

public record JobSummaryResponse(
        Map<JobStatus, Long> counts
) {
}
