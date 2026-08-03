package com.imgservice.transform_service.controller;

import com.imgservice.transform_service.dto.TransformJobResponse;
import com.imgservice.transform_service.dto.TransformRequest;
import com.imgservice.transform_service.service.TransformService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/images")
@RequiredArgsConstructor
@Slf4j
public class TransformController {

    private final TransformService transformService;

    // POST /images/:id/transform — submit a transform job
    @PostMapping("/{imageId}/transform")
    public ResponseEntity<TransformJobResponse> transform(
            @PathVariable UUID imageId,
            @RequestBody TransformRequest request,
            @RequestHeader("X-User-Id") String userId) {

        log.info("=== TRANSFORM REQUEST RECEIVED ===");
        log.info("imageId: {}", imageId);
        log.info("userId: {}", userId);
        log.info("request: {}", request);

        try {
            TransformJobResponse response =
                    transformService.submitJob(
                            imageId,
                            UUID.fromString(userId),
                            request);

            log.info("=== TRANSFORM SUCCESS: {} ===",
                    response.getJobId());

            return ResponseEntity
                    .status(HttpStatus.ACCEPTED)
                    .body(response);

        } catch (Exception e) {
            log.error("=== TRANSFORM CONTROLLER ERROR ===");
            log.error("Type: {}", e.getClass().getName());
            log.error("Message: {}", e.getMessage());
            log.error("Cause: {}", e.getCause());
            e.printStackTrace();
            throw e;
        }
    }

    // GET /images/:imageId/jobs/:jobId — check job status
    @GetMapping("/{imageId}/jobs/{jobId}")
    public ResponseEntity<TransformJobResponse> getJob(
            @PathVariable UUID imageId,
            @PathVariable UUID jobId,
            @RequestHeader("X-User-Id") String userId) {

        return ResponseEntity.ok(
                transformService.getJob(
                        jobId, UUID.fromString(userId)));
    }

    // GET /images/:imageId/jobs — list all jobs for image
    @GetMapping("/{imageId}/jobs")
    public ResponseEntity<List<TransformJobResponse>> listJobs(
            @PathVariable UUID imageId,
            @RequestHeader("X-User-Id") String userId) {

        return ResponseEntity.ok(
                transformService.getJobsForImage(imageId));
    }
}