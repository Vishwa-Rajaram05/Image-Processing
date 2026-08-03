package com.imgservice.image_service.dto;

import com.imgservice.image_service.entity.Image;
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
public class ImageResponse {

    private UUID id;
    private String filename;
    private String contentType;
    private Long sizeBytes;
    private Integer width;
    private Integer height;
    private String url;
    private LocalDateTime createdAt;

    // Convert Entity → DTO
    public static ImageResponse from(Image image, String url) {
        return ImageResponse.builder()
                .id(image.getId())
                .filename(image.getFilename())
                .contentType(image.getContentType())
                .sizeBytes(image.getSizeBytes())
                .width(image.getWidth())
                .height(image.getHeight())
                .url(url)
                .createdAt(image.getCreatedAt())
                .build();
    }
}