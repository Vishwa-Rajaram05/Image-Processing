-- V3: Create transform jobs table
-- Every time a user requests a transformation (resize, crop etc.)
-- we create a job record here to track its progress
-- Status goes: PENDING → PROCESSING → DONE (or FAILED)

CREATE TYPE job_status AS ENUM (
    'PENDING',
    'PROCESSING',
    'DONE',
    'FAILED'
);

CREATE TABLE transform_jobs (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    image_id        UUID        NOT NULL REFERENCES images(id) ON DELETE CASCADE,
    user_id         UUID        NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    params_json     TEXT        NOT NULL,
    result_key      VARCHAR(500),
    status          job_status  NOT NULL DEFAULT 'PENDING',
    error_message   TEXT,
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    completed_at    TIMESTAMP
);

CREATE INDEX idx_jobs_image_id ON transform_jobs(image_id);
CREATE INDEX idx_jobs_user_id  ON transform_jobs(user_id);
CREATE INDEX idx_jobs_status   ON transform_jobs(status);