package com.imgservice.image_service.controller;

import com.imgservice.image_service.dto.ImageResponse;
import com.imgservice.image_service.dto.PageResponse;
import com.imgservice.image_service.exception.BadRequestException;
import com.imgservice.image_service.service.ImageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/images")
@RequiredArgsConstructor
@Slf4j
public class ImageController {

    private final ImageService imageService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestHeader("X-User-Id") String userId) throws IOException {

        // Validate file is not empty
        if (file.isEmpty()) {
            throw new BadRequestException("Please select a file to upload");
        }

        // Validate file size (10MB max)
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new BadRequestException(
                    "File size must not exceed 10MB. " +
                            "Your file: " + (file.getSize() / 1024 / 1024) + "MB");
        }

        // Validate content type
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BadRequestException(
                    "Only image files are allowed. " +
                            "Received: " + contentType);
        }

        ImageResponse response = imageService.uploadImage(
                file, UUID.fromString(userId));

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // GET /images?page=0&limit=10 — list all images
    @GetMapping
    public ResponseEntity<PageResponse<ImageResponse>> list(
            @RequestHeader("X-User-Id") String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {

        return ResponseEntity.ok(
                imageService.listImages(
                        UUID.fromString(userId), page, limit));
    }

    // GET /images/{id} — get single image
    @GetMapping("/{id}")
    public ResponseEntity<ImageResponse> getImage(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId) {

        return ResponseEntity.ok(
                imageService.getImage(id, UUID.fromString(userId)));
    }

    // DELETE /images/{id} — delete image
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteImage(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId) {

        imageService.deleteImage(id, UUID.fromString(userId));
        return ResponseEntity.noContent().build();
    }


}