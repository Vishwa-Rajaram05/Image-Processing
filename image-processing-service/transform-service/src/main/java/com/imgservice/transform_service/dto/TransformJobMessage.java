package com.imgservice.transform_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransformJobMessage {
    private UUID jobId;
    private UUID imageId;
    private UUID userId;
    private String originalKey;
    private String contentType;
    private TransformRequest params;
    private String cacheKey;
}

