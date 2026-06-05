-- V2: Create the images table
-- This stores METADATA about uploaded images
-- The actual image bytes live in MinIO/S3
-- We only store the "address" (key) here

CREATE TABLE images (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    original_key    VARCHAR(500) NOT NULL,
    filename        VARCHAR(255) NOT NULL,
    content_type    VARCHAR(100) NOT NULL,
    size_bytes      BIGINT       NOT NULL,
    width           INTEGER,
    height          INTEGER,
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- ON DELETE CASCADE means: if a user is deleted,
-- all their images are automatically deleted too

CREATE INDEX idx_images_user_id    ON images(user_id);
CREATE INDEX idx_images_created_at ON images(created_at DESC);