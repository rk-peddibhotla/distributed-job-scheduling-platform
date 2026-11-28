CREATE TABLE workers (
    id UUID PRIMARY KEY,
    worker_name VARCHAR(100) NOT NULL,
    last_heartbeat TIMESTAMPTZ NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE jobs (
    id UUID PRIMARY KEY,
    job_type VARCHAR(50) NOT NULL,
    payload JSONB NOT NULL,
    priority VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    scheduled_at TIMESTAMPTZ NOT NULL,

    max_attempts INTEGER NOT NULL DEFAULT 3,
    attempt_count INTEGER NOT NULL DEFAULT 0,

    idempotency_key VARCHAR(100),
    next_attempt_at TIMESTAMPTZ,

    last_error TEXT,

    lease_owner UUID,
    lease_token UUID,
    lease_expires_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMPTZ,

    CONSTRAINT chk_jobs_max_attempts
        CHECK (max_attempts > 0),

    CONSTRAINT chk_jobs_attempt_count
        CHECK (attempt_count >= 0 AND attempt_count <= max_attempts),

    CONSTRAINT chk_jobs_priority
        CHECK (priority IN ('HIGH', 'NORMAL', 'LOW')),

    CONSTRAINT chk_jobs_status
        CHECK (status IN (
            'SCHEDULED',
            'QUEUED',
            'RUNNING',
            'RETRY_WAIT',
            'SUCCEEDED',
            'FAILED',
            'CANCELLED'
        )),

    CONSTRAINT uq_jobs_idempotency_key
        UNIQUE (idempotency_key),

    CONSTRAINT fk_jobs_lease_owner
        FOREIGN KEY (lease_owner)
        REFERENCES workers(id)
);

CREATE TABLE job_attempts (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL,
    attempt_number INTEGER NOT NULL,
    worker_id UUID,
    status VARCHAR(20) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    error_message TEXT,

    CONSTRAINT fk_job_attempts_job
        FOREIGN KEY (job_id)
        REFERENCES jobs(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_job_attempts_worker
        FOREIGN KEY (worker_id)
        REFERENCES workers(id),

    CONSTRAINT uq_job_attempts_number
        UNIQUE (job_id, attempt_number),

    CONSTRAINT chk_job_attempts_number
        CHECK (attempt_number > 0),

    CONSTRAINT chk_job_attempts_status
        CHECK (status IN (
            'RUNNING',
            'SUCCEEDED',
            'FAILED',
            'ABANDONED'
        ))
);

CREATE TABLE job_outbox (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    event_key VARCHAR(150) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    publish_attempts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ,
    last_error TEXT,

    CONSTRAINT fk_job_outbox_job
        FOREIGN KEY (job_id)
        REFERENCES jobs(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_job_outbox_event_key
        UNIQUE (event_key),

    CONSTRAINT chk_job_outbox_status
        CHECK (status IN ('PENDING', 'PUBLISHED'))
);

CREATE INDEX idx_jobs_status_scheduled_at
    ON jobs(status, scheduled_at);

CREATE INDEX idx_jobs_status_next_attempt_at
    ON jobs(status, next_attempt_at);

CREATE INDEX idx_jobs_status_priority_scheduled_at
    ON jobs(status, priority, scheduled_at);

CREATE INDEX idx_job_attempts_job_id
    ON job_attempts(job_id);

CREATE INDEX idx_job_outbox_status_created_at
    ON job_outbox(status, created_at);

CREATE INDEX idx_workers_last_heartbeat
    ON workers(last_heartbeat);