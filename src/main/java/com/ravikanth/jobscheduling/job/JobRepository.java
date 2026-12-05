
package com.ravikanth.jobscheduling.job;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    Optional<Job> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT j
            FROM Job j
            WHERE j.id = :jobId
            """)
    Optional<Job> findByIdForUpdate(
            @Param("jobId") UUID jobId
    );

    @Query("""
            SELECT j.status, COUNT(j)
            FROM Job j
            GROUP BY j.status
            """)
    List<Object[]> countJobsByStatus();

    @Modifying
    @Query(value = """
            WITH due_jobs AS (
                SELECT id
                FROM jobs
                WHERE
                    (status = 'SCHEDULED' AND scheduled_at <= :now)
                    OR
                    (status = 'RETRY_WAIT' AND next_attempt_at <= :now)
                ORDER BY
                    CASE priority
                        WHEN 'HIGH' THEN 1
                        WHEN 'NORMAL' THEN 2
                        WHEN 'LOW' THEN 3
                    END,
                    CASE
                        WHEN status = 'SCHEDULED' THEN scheduled_at
                        ELSE next_attempt_at
                    END
                LIMIT :batchSize
                FOR UPDATE SKIP LOCKED
            ),
            queued_jobs AS (
                UPDATE jobs j
                SET
                    status = 'QUEUED',
                    updated_at = :now,
                    next_attempt_at = NULL
                FROM due_jobs d
                WHERE j.id = d.id
                RETURNING
                    j.id,
                    j.job_type,
                    j.payload,
                    j.priority,
                    j.attempt_count
            ),
            job_event_rows AS (
                INSERT INTO job_events (
                    job_id,
                    event_type,
                    details,
                    occurred_at
                )
                SELECT
                    q.id,
                    'JOB_QUEUED',
                    jsonb_build_object(
                        'jobType', q.job_type,
                        'priority', q.priority
                    ),
                    :now
                FROM queued_jobs q
                RETURNING job_id
            )
            INSERT INTO job_outbox (
                id,
                job_id,
                event_type,
                event_key,
                payload,
                status,
                publish_attempts,
                created_at
            )
            SELECT
                gen_random_uuid(),
                q.id,
                'JOB_QUEUED',
                'JOB_QUEUED:' || q.id::text || ':' ||
                    (q.attempt_count + 1)::text,
                jsonb_build_object(
                    'jobId', q.id,
                    'jobType', q.job_type,
                    'payload', q.payload,
                    'priority', q.priority
                ),
                'PENDING',
                0,
                :now
            FROM queued_jobs q
            """, nativeQuery = true)
    int enqueueDueJobs(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Query(value = """
            WITH expired_jobs AS (
                SELECT
                    id,
                    job_type,
                    payload,
                    priority,
                    attempt_count,
                    lease_owner
                FROM jobs
                WHERE status = 'RUNNING'
                  AND lease_expires_at <= :now
                ORDER BY lease_expires_at
                LIMIT :batchSize
                FOR UPDATE SKIP LOCKED
            ),
            abandoned_attempts AS (
                UPDATE job_attempts ja
                SET
                    status = 'ABANDONED',
                    completed_at = :now,
                    error_message = 'Worker lease expired before job completion'
                FROM expired_jobs e
                WHERE ja.job_id = e.id
                  AND ja.attempt_number = e.attempt_count
                  AND ja.status = 'RUNNING'
            ),
            recovered_jobs AS (
                UPDATE jobs j
                SET
                    status = 'QUEUED',
                    lease_owner = NULL,
                    lease_token = NULL,
                    lease_expires_at = NULL,
                    next_attempt_at = NULL,
                    last_error = 'Worker lease expired before job completion',
                    finished_at = NULL,
                    updated_at = :now
                FROM expired_jobs e
                WHERE j.id = e.id
                RETURNING
                    j.id,
                    j.job_type,
                    j.payload,
                    j.priority,
                    j.attempt_count
            ),
            recovery_events AS (
                INSERT INTO job_events (
                    job_id,
                    event_type,
                    worker_id,
                    attempt_number,
                    details,
                    occurred_at
                )
                SELECT
                    r.id,
                    'JOB_RECOVERED',
                    e.lease_owner,
                    e.attempt_count,
                    jsonb_build_object(
                        'reason', 'Worker lease expired before job completion',
                        'previousStatus', 'RUNNING',
                        'newStatus', 'QUEUED'
                    ),
                    :now
                FROM recovered_jobs r
                JOIN expired_jobs e ON e.id = r.id
                RETURNING job_id
            )
            INSERT INTO job_outbox (
                id,
                job_id,
                event_type,
                event_key,
                payload,
                status,
                publish_attempts,
                created_at
            )
            SELECT
                gen_random_uuid(),
                r.id,
                'JOB_QUEUED',
                'JOB_QUEUED:' || r.id::text || ':' ||
                    (r.attempt_count + 1)::text,
                jsonb_build_object(
                    'jobId', r.id,
                    'jobType', r.job_type,
                    'payload', r.payload,
                    'priority', r.priority
                ),
                'PENDING',
                0,
                :now
            FROM recovered_jobs r
            """, nativeQuery = true)
    int recoverExpiredJobs(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );
}
