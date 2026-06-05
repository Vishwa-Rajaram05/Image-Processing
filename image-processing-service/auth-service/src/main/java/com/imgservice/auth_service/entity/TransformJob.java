package com.imgservice.auth_service.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transform_jobs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransformJob {

    // This matches the job_status ENUM we created in V3 SQL
    public enum Status {
        PENDING, PROCESSING, DONE, FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id", nullable = false)
    private Image image;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Stores the transformation request as JSON string
    // e.g. {"resize":{"width":300,"height":200},"rotate":90}
    @Column(name = "params_json", nullable = false, columnDefinition = "TEXT")
    private String paramsJson;

    // S3 key of the transformed output — filled when job is DONE
    @Column(name = "result_key", length = 500)
    private String resultKey;

    @Enumerated(EnumType.STRING)  // stores "PENDING" not 0, 1, 2...
    @Column(nullable = false)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}