package com.imgservice.transform_service.dto;

import com.imgservice.transform_service.entity.TransformJob;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransformJobResponse {

    private UUID jobId;
    private UUID imageId;
    private String status;
    private String resultUrl;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    public static TransformJobResponse from(
            TransformJob job, String resultUrl) {
        return TransformJobResponse.builder()
                .jobId(job.getId())
                .imageId(job.getImage().getId())
                .status(job.getStatus().name())
                .resultUrl(resultUrl)
                .errorMessage(job.getErrorMessage())
                .createdAt(job.getCreatedAt())
                .completedAt(job.getCompletedAt())
                .build();
    }
}