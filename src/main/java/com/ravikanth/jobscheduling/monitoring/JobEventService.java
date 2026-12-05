package com.ravikanth.jobscheduling.monitoring;

import com.ravikanth.jobscheduling.api.JobEventResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Service
@Profile("control-plane")
public class JobEventService {

    private final JdbcTemplate jdbcTemplate;

    public JobEventService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<JobEventResponse> getRecentEvents(int limit) {
        return jdbcTemplate.query(
                """
                SELECT
                    e.event_id,
                    e.job_id,
                    e.event_type,
                    e.worker_id,
                    w.worker_name,
                    e.attempt_number,
                    e.details::text AS details,
                    e.occurred_at
                FROM job_events e
                LEFT JOIN workers w ON w.id = e.worker_id
                ORDER BY e.event_id DESC
                LIMIT ?
                """,
                (rs, rowNum) -> mapEvent(rs),
                limit
        );
    }

    private JobEventResponse mapEvent(ResultSet rs) throws SQLException {
        return new JobEventResponse(
                rs.getLong("event_id"),
                rs.getObject("job_id", java.util.UUID.class),
                rs.getString("event_type"),
                rs.getObject("worker_id", java.util.UUID.class),
                rs.getString("worker_name"),
                (Integer) rs.getObject("attempt_number"),
                rs.getString("details"),
                rs.getTimestamp("occurred_at").toInstant()
        );
    }
}