package com.imgservice.storage_service.controller;

import com.imgservice.storage_service.dto.PresignedUrlResponse;
import com.imgservice.storage_service.dto.UploadResponse;
import com.imgservice.storage_service.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/storage")
@RequiredArgsConstructor
@Slf4j
public class StorageController {

    private final StorageService storageService;

    // Upload a file — called internally by image-service
    @PostMapping(value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("key") String key) throws IOException {

        storageService.upload(key, file.getBytes(),
                file.getContentType());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UploadResponse(key,
                        storageService.generatePresignedUrl(key)));
    }

    // Get a pre-signed URL for any stored key
    @GetMapping("/url")
    public ResponseEntity<PresignedUrlResponse> getUrl(
            @RequestParam("key") String key) {

        if (!storageService.exists(key)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
                new PresignedUrlResponse(key,
                        storageService.generatePresignedUrl(key)));
    }

    // Delete a file by key
    @DeleteMapping
    public ResponseEntity<Void> delete(
            @RequestParam("key") String key) {
        storageService.delete(key);
        return ResponseEntity.noContent().build();
    }

    // Health check — confirms MinIO connection works
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Storage service is running");
    }
}