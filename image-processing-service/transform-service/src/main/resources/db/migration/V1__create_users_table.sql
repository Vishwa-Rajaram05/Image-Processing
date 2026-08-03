-- V1: Create the users table
-- This stores all registered user accounts
-- UUID is used instead of integer ID for security
-- (hackers can't guess IDs like they can with 1, 2, 3...)

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE users (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    username    VARCHAR(50) UNIQUE NOT NULL,
    email       VARCHAR(100) UNIQUE NOT NULL,
    password    VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMP   NOT NULL DEFAULT NOW()
);

-- Indexes speed up lookups
-- Without indexes, every login would scan the ENTIRE table
-- With indexes, PostgreSQL jumps directly to the right row
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_email    ON users(email);