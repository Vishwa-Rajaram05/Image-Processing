package com.imgservice.transform_service.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.imgservice.transform_service.dto.TransformJobMessage;
import com.imgservice.transform_service.entity.TransformJob;
import com.imgservice.transform_service.repository.TransformJobRepository;
import com.imgservice.transform_service.service.CacheService;
import com.imgservice.transform_service.service.TransformExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransformConsumer {

    private final TransformJobRepository jobRepository;
    private final TransformExecutor executor;
    private final S3Client s3Client;
    private final ObjectMapper objectMapper;
    private final CacheService cacheService;

    @Value("${storage.bucket-name}")
    private String bucketName;

    @Value("${storage.endpoint}")
    private String storageEndpoint;

    @KafkaListener(
            topics = TransformProducer.TOPIC,
            groupId = "transform-workers",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(String messageJson) {
        log.info("Received raw Kafka message");

        TransformJobMessage message;
        try {
            // Deserialize JSON string to object
            message = objectMapper.readValue(
                    messageJson, TransformJobMessage.class);
        } catch (Exception e) {
            log.error("Failed to deserialize message: {}",
                    e.getMessage());
            return;
        }

        log.info("Processing job: {} for image: {}",
                message.getJobId(), message.getImageId());

        // Mark as PROCESSING
        jobRepository.updateStatus(
                message.getJobId(),
                TransformJob.Status.PROCESSING);

        try {
            // Download original from MinIO
            byte[] originalBytes = s3Client.getObjectAsBytes(
                    GetObjectRequest.builder()
                            .bucket(bucketName)
                            .key(message.getOriginalKey())
                            .build()
            ).asByteArray();

            log.debug("Downloaded {} bytes",
                    originalBytes.length);

            // Apply transformations
            byte[] transformedBytes = executor.execute(
                    originalBytes,
                    message.getParams(),
                    message.getContentType()
            );

            log.debug("Transformed to {} bytes",
                    transformedBytes.length);

            // Build result key
            String format = message.getParams().getFormat()
                    != null
                    ? message.getParams().getFormat().toLowerCase()
                    : "jpg";

            String resultKey = "users/"
                    + message.getUserId()
                    + "/transformed/"
                    + message.getJobId()
                    + "." + format;

            // Upload to MinIO
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucketName)
                            .key(resultKey)
                            .contentType("image/" + format)
                            .contentLength(
                                    (long) transformedBytes.length)
                            .build(),
                    RequestBody.fromBytes(transformedBytes)
            );

            log.info("Uploaded result: {}", resultKey);

            // ── CACHE THE RESULT ──────────────────────────────
            // Next time same transform is requested → instant return
            if (message.getCacheKey() != null) {
                cacheService.put(message.getCacheKey(), resultKey);
                log.info("✅ Cached result for key: {}",
                        message.getCacheKey());
            }

            // Mark as DONE
            jobRepository.updateStatusAndResult(
                    message.getJobId(),
                    TransformJob.Status.DONE,
                    resultKey,
                    LocalDateTime.now()
            );

            // Mark as DONE
            jobRepository.updateStatusAndResult(
                    message.getJobId(),
                    TransformJob.Status.DONE,
                    resultKey,
                    LocalDateTime.now()
            );

            log.info("✅ Job DONE: {}", message.getJobId());

        } catch (Exception e) {
            log.error("❌ Job FAILED: {}",
                    message.getJobId(), e);

            jobRepository.updateStatusAndError(
                    message.getJobId(),
                    TransformJob.Status.FAILED,
                    e.getMessage(),
                    LocalDateTime.now()
            );
        }
    }
}