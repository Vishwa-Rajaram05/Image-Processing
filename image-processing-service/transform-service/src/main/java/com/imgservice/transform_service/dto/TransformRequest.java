package com.imgservice.transform_service.dto;

import lombok.Data;

@Data
public class TransformRequest {

    private ResizeParams resize;
    private CropParams crop;
    private Integer rotate;
    private String format;
    private FilterParams filters;
    private String watermark;
    private Boolean flip;
    private Boolean mirror;
    private Double quality;

    @Data
    public static class ResizeParams {
        private Integer width;
        private Integer height;
    }

    @Data
    public static class CropParams {
        private Integer width;
        private Integer height;
        private Integer x;
        private Integer y;
    }

    @Data
    public static class FilterParams {
        private Boolean grayscale;
        private Boolean sepia;
    }
}