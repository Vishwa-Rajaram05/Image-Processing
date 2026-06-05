package com.imgservice.storage_service.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "storage")
// @ConfigurationProperties reads all "storage.*" from application.yml
// and maps them to these fields automatically
public class StorageProperties {

    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName;
    private String region;
    private int presignedUrlExpiryMinutes;
}