package com.ravikanth.jobscheduling.job;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JobRecoveryTests {

    @Test
    void requeueAfterLeaseExpiryShouldReturnRunningJobToQueued() {

        Job job = new Job(
                UUID.randomUUID(),
                JobType.REPORT_GENERATION,
                Map.of("reportName", "daily-report"),
                JobPriority.NORMAL,
                Instant.parse("2026-12-01T10:00:00Z"),
                3,
                null
        );

        setJobStatusToQueued(job);

        UUID workerId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();

        job.claim(
                workerId,
                leaseToken,
                Instant.parse("2026-12-01T10:01:00Z")
        );

        assertEquals(JobStatus.RUNNING, job.getStatus());
        assertEquals(workerId, job.getLeaseOwner());
        assertEquals(leaseToken, job.getLeaseToken());
        assertNotNull(job.getLeaseExpiresAt());

        job.requeueAfterLeaseExpiry();

        assertEquals(JobStatus.QUEUED, job.getStatus());
        assertNull(job.getLeaseOwner());
        assertNull(job.getLeaseToken());
        assertNull(job.getLeaseExpiresAt());
        assertNull(job.getNextAttemptAt());
        assertNull(job.getFinishedAt());
        assertEquals(
                "Worker lease expired before job completion",
                job.getLastError()
        );
        assertEquals(1, job.getAttemptCount());
    }

    private void setJobStatusToQueued(Job job) {
        try {
            var statusField = Job.class.getDeclaredField("status");
            statusField.setAccessible(true);
            statusField.set(job, JobStatus.QUEUED);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "Unable to prepare test fixture",
                    exception
            );
        }
    }
}
