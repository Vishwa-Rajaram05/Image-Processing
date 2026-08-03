package com.imgservice.transform_service.service;

import com.imgservice.transform_service.dto.TransformJobMessage;
import com.imgservice.transform_service.dto.TransformJobResponse;
import com.imgservice.transform_service.dto.TransformRequest;
import com.imgservice.transform_service.entity.Image;
import com.imgservice.transform_service.entity.TransformJob;
import com.imgservice.transform_service.entity.User;
import com.imgservice.transform_service.exception.ResourceNotFoundException;
import com.imgservice.transform_service.kafka.TransformProducer;
import com.imgservice.transform_service.repository.ImageRepository;
import com.imgservice.transform_service.repository.TransformJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransformService {

    private final TransformJobRepository jobRepository;
    private final ImageRepository imageRepository;
    private final TransformProducer producer;
    private final CacheService cacheService;

    @Value("${storage.endpoint}")
    private String storageEndpoint;

    @Value("${storage.bucket-name}")
    private String bucketName;

    @Transactional
    public TransformJobResponse submitJob(
            UUID imageId,
            UUID userId,
            TransformRequest request) {

        log.info("Submitting transform job for image: {}", imageId);


        // ── STEP 1: CHECK CACHE FIRST ─────────────────────
        String cacheKey = cacheService.buildCacheKey(
                imageId, request);
        Optional<String> cachedResult = cacheService.get(cacheKey);

        if (cachedResult.isPresent()) {
            log.info("✅ Cache HIT — returning cached result");
            String resultKey = cachedResult.get();
            String resultUrl = storageEndpoint + "/"
                    + bucketName + "/" + resultKey;

            // Return a DONE response immediately
            return TransformJobResponse.builder()
                    .imageId(imageId)
                    .status("DONE")
                    .resultUrl(resultUrl)
                    .completedAt(LocalDateTime.now())
                    .build();
        }

        log.info("Cache MISS — submitting to Kafka");

        // ── STEP 2: FIND IMAGE ────────────────────────────
        Image image = imageRepository.findById(imageId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Image not found: " + imageId));

        // ── STEP 3: SERIALIZE PARAMS ──────────────────────
        String paramsJson;
        try {
            paramsJson = new com.fasterxml.jackson
                    .databind.ObjectMapper()
                    .writeValueAsString(request);
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to serialize params", e);
        }

        // ── STEP 4: CREATE JOB RECORD ─────────────────────
        User user = new User();
        user.setId(userId);

        TransformJob job = TransformJob.builder()
                .image(image)
                .user(user)
                .paramsJson(paramsJson)
                .status(TransformJob.Status.PENDING)
                .build();

        job = jobRepository.save(job);
        log.info("Job created: {}", job.getId());

        // ── STEP 5: PUBLISH TO KAFKA ──────────────────────
        producer.publish(TransformJobMessage.builder()
                .jobId(job.getId())
                .imageId(imageId)
                .userId(userId)
                .originalKey(image.getOriginalKey())
                .contentType(image.getContentType())
                .params(request)
                .cacheKey(cacheKey)  // pass cache key to worker
                .build());

        log.info("Job published to Kafka: {}", job.getId());
        return TransformJobResponse.from(job, null);
        // Add this to see exact error:
        try {
            Image image = imageRepository.findById(imageId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Image not found: " + imageId));

            log.info("Found image: {}", image.getFilename());

            String paramsJson;
            try {
                paramsJson = new com.fasterxml.jackson.databind
                        .ObjectMapper()
                        .writeValueAsString(request);
            } catch (Exception e) {
                log.error("Failed to serialize params", e);
                throw new RuntimeException(
                        "Failed to serialize params", e);
            }

            User user = new User();
            user.setId(userId);

            TransformJob job = TransformJob.builder()
                    .image(image)
                    .user(user)
                    .paramsJson(paramsJson)
                    .status(TransformJob.Status.PENDING)
                    .build();

            job = jobRepository.save(job);
            log.info("Job saved: {}", job.getId());

            producer.publish(TransformJobMessage.builder()
                    .jobId(job.getId())
                    .imageId(imageId)
                    .userId(userId)
                    .originalKey(image.getOriginalKey())
                    .contentType(image.getContentType())
                    .params(request)
                    .build());

            log.info("Job published to Kafka: {}", job.getId());
            return TransformJobResponse.from(job, null);

        } catch (Exception e) {
            // This will show us the REAL error
            log.error("REAL ERROR in submitJob: {}",
                    e.getMessage(), e);
            throw e;
        }
    }

    public TransformJobResponse getJob(
            UUID jobId, UUID userId) {

        TransformJob job = jobRepository
                .findByIdAndUser_Id(jobId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Job not found: " + jobId));

        String resultUrl = null;
        if (job.getResultKey() != null) {
            resultUrl = storageEndpoint
                    + "/" + bucketName
                    + "/" + job.getResultKey();
        }

        return TransformJobResponse.from(job, resultUrl);
    }

    public java.util.List<TransformJobResponse> getJobsForImage(
            UUID imageId) {

        return jobRepository.findByImage_Id(imageId)
                .stream()
                .map(job -> {
                    String url = job.getResultKey() != null
                            ? storageEndpoint + "/" + bucketName
                            + "/" + job.getResultKey()
                            : null;
                    return TransformJobResponse.from(job, url);
                })
                .toList();
    }
}