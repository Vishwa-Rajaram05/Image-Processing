-- V4: Fix job_status ENUM to VARCHAR
-- Must drop default value first before changing type

-- Step 1: Remove the default value that depends on job_status enum
ALTER TABLE transform_jobs
    ALTER COLUMN status DROP DEFAULT;

-- Step 2: Change column type from ENUM to VARCHAR
ALTER TABLE transform_jobs
    ALTER COLUMN status TYPE VARCHAR(20)
    USING status::VARCHAR;

-- Step 3: Set a new default using plain string
ALTER TABLE transform_jobs
    ALTER COLUMN status SET DEFAULT 'PENDING';

-- Step 4: Now safe to drop the enum type
DROP TYPE IF EXISTS job_status CASCADE;