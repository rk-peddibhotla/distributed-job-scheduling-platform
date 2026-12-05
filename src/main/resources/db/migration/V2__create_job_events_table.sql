CREATE TABLE job_events (
    event_id BIGSERIAL PRIMARY KEY,
    job_id UUID NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    worker_id UUID,
    attempt_number INTEGER,
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_job_events_job
        FOREIGN KEY (job_id)
        REFERENCES jobs(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_job_events_worker
        FOREIGN KEY (worker_id)
        REFERENCES workers(id),

    CONSTRAINT chk_job_events_attempt_number
        CHECK (attempt_number IS NULL OR attempt_number > 0)
);

CREATE INDEX idx_job_events_job_id_event_id
    ON job_events(job_id, event_id);

CREATE INDEX idx_job_events_occurred_at
    ON job_events(occurred_at);