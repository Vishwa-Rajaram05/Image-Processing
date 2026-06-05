package com.imgservice.storage_service.service;

import com.imgservice.storage_service.config.StorageProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class StorageService {

    private final S3Client s3Client;
    private final StorageProperties properties;

    public String upload(String key, byte[] data, String contentType) {
        log.info("Uploading file: {} ({} bytes)", key, data.length);

        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(properties.getBucketName())
                        .key(key)
                        .contentType(contentType)
                        .contentLength((long) data.length)
                        .build(),
                RequestBody.fromBytes(data)
        );

        log.info("Upload successful: {}", key);
        return key;
    }

    public byte[] download(String key) {
        log.info("Downloading file: {}", key);
        return s3Client.getObjectAsBytes(
                GetObjectRequest.builder()
                        .bucket(properties.getBucketName())
                        .key(key)
                        .build()
        ).asByteArray();
    }

    public void delete(String key) {
        log.info("Deleting file: {}", key);
        s3Client.deleteObject(
                DeleteObjectRequest.builder()
                        .bucket(properties.getBucketName())
                        .key(key)
                        .build()
        );
    }

    // Builds direct MinIO URL — no presigner needed
    // Result: http://localhost:9000/imgservice-bucket/myimage.png
    public String generatePresignedUrl(String key) {
        return properties.getEndpoint()
                + "/"
                + properties.getBucketName()
                + "/"
                + key;
    }

    public boolean exists(String key) {
        try {
            s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(properties.getBucketName())
                            .key(key)
                            .build()
            );
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    public void initBucket() {
        String bucket = properties.getBucketName();
        try {
            s3Client.headBucket(
                    HeadBucketRequest.builder()
                            .bucket(bucket)
                            .build()
            );
            log.info("Bucket already exists: {}", bucket);
        } catch (NoSuchBucketException e) {
            log.info("Creating bucket: {}", bucket);
            s3Client.createBucket(
                    CreateBucketRequest.builder()
                            .bucket(bucket)
                            .build()
            );
            log.info("Bucket created: {}", bucket);
        }
    }
}