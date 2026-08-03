package com.imgservice.image_service.service;

import com.imgservice.image_service.dto.ImageResponse;
import com.imgservice.image_service.dto.PageResponse;
import com.imgservice.image_service.entity.Image;
import com.imgservice.image_service.entity.User;
import com.imgservice.image_service.exception.BadRequestException;
import com.imgservice.image_service.exception.ResourceNotFoundException;
import com.imgservice.image_service.repository.ImageRepository;
import com.imgservice.image_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImageService {

    private final ImageRepository imageRepository;
    private final UserRepository userRepository;
    private final S3Client s3Client;

    @Value("${storage.bucket-name}")
    private String bucketName;

    @Value("${storage.endpoint}")
    private String storageEndpoint;

    // ── UPLOAD ─────────────────────────────────────────────
    @Transactional
    public ImageResponse uploadImage(MultipartFile file,
                                     UUID userId) throws IOException {
        log.info("Uploading image for user: {}", userId);

        // Step 1: Validate file type
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BadRequestException(
                    "File must be an image (JPEG, PNG, WebP, etc.)");
        }

        // Step 2: Validate file size (max 10MB)
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new BadRequestException(
                    "File size must not exceed 10MB");
        }

        // Step 3: Read image to get dimensions
        byte[] bytes = file.getBytes();
        BufferedImage buffered = ImageIO.read(
                new ByteArrayInputStream(bytes));

        if (buffered == null) {
            throw new BadRequestException(
                    "Could not read image — file may be corrupted");
        }

        int width = buffered.getWidth();
        int height = buffered.getHeight();
        log.debug("Image dimensions: {}x{}", width, height);

        // Step 4: Find the user
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        // Step 5: Generate unique S3 key
        // Format: users/{userId}/original/{uuid}_{filename}
        String key = "users/" + userId
                + "/original/"
                + UUID.randomUUID()
                + "_" + file.getOriginalFilename();

        // Step 6: Upload to MinIO
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .contentType(contentType)
                        .contentLength((long) bytes.length)
                        .build(),
                RequestBody.fromBytes(bytes)
        );
        log.info("Uploaded to MinIO: {}", key);

        // Step 7: Save metadata to PostgreSQL
        Image image = Image.builder()
                .user(user)
                .originalKey(key)
                .filename(file.getOriginalFilename())
                .contentType(contentType)
                .sizeBytes(file.getSize())
                .width(width)
                .height(height)
                .build();

        Image saved = imageRepository.save(image);

        saved = imageRepository.findById(saved.getId()).orElse(saved);

        log.info("Image metadata saved with ID: {}", saved.getId());

        // Step 8: Return response with URL
        String url = buildUrl(key);
        return ImageResponse.from(saved, url);
    }

    // ── LIST ───────────────────────────────────────────────
    public PageResponse<ImageResponse> listImages(UUID userId,
                                                  int page,
                                                  int limit) {
        Pageable pageable = PageRequest.of(
                page,
                Math.min(limit, 50), // max 50 per page
                Sort.by("createdAt").descending()
        );

        Page<Image> images = imageRepository
                .findByUser_Id(userId, pageable);

        return PageResponse.of(
                images.map(img ->
                        ImageResponse.from(img, buildUrl(img.getOriginalKey())))
        );
    }

    // ── GET ONE ────────────────────────────────────────────
    public ImageResponse getImage(UUID imageId, UUID userId) {
        Image image = imageRepository
                .findByIdAndUser_Id(imageId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Image not found"));

        return ImageResponse.from(image,
                buildUrl(image.getOriginalKey()));
    }

    // ── DELETE ─────────────────────────────────────────────
    @Transactional
    public void deleteImage(UUID imageId, UUID userId) {
        Image image = imageRepository
                .findByIdAndUser_Id(imageId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Image not found"));

        // Delete from MinIO first
        s3Client.deleteObject(
                DeleteObjectRequest.builder()
                        .bucket(bucketName)
                        .key(image.getOriginalKey())
                        .build()
        );

        // Then delete from PostgreSQL
        imageRepository.delete(image);
        log.info("Deleted image: {}", imageId);
    }

    // Build direct MinIO URL
    private String buildUrl(String key) {
        return storageEndpoint + "/" + bucketName + "/" + key;
    }
}