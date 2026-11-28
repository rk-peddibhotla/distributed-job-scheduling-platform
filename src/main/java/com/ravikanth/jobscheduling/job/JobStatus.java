package com.ravikanth.jobscheduling.job;

public enum JobStatus {
    SCHEDULED,
    QUEUED,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED,
    CANCELLED
}