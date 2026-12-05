package com.ravikanth.jobscheduling.monitoring;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class JobEventRecorder {

    private final JdbcTemplate jdbcTemplate;

    public JobEventRecorder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void record(
            UUID jobId,
            String eventType,
            UUID workerId,
            Integer attemptNumber,
            String detailsJson) {

        jdbcTemplate.update(
                """
                INSERT INTO job_events (
                    job_id,
                    event_type,
                    worker_id,
                    attempt_number,
                    details
                )
                VALUES (?, ?, ?, ?, CAST(? AS jsonb))
                """,
                jobId,
                eventType,
                workerId,
                attemptNumber,
                detailsJson == null ? "{}" : detailsJson
        );
    }
}