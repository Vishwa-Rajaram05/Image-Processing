package com.imgservice.transform_service.service;

import com.imgservice.transform_service.dto.TransformRequest;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.imgscalr.Scalr;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Service
@Slf4j
public class TransformExecutor {

    public byte[] execute(byte[] imageBytes,
                          TransformRequest params,
                          String originalContentType)
            throws IOException {

        log.info("Executing transformations: {}",
                params);

        // Read image bytes into BufferedImage
        BufferedImage image = ImageIO.read(
                new ByteArrayInputStream(imageBytes));

        if (image == null) {
            throw new IllegalArgumentException(
                    "Cannot read image bytes");
        }

        // ── RESIZE ───────────────────────────────────────
        if (params.getResize() != null) {
            int width = params.getResize().getWidth() != null
                    ? params.getResize().getWidth()
                    : image.getWidth();
            int height = params.getResize().getHeight() != null
                    ? params.getResize().getHeight()
                    : image.getHeight();

            log.debug("Resizing to {}x{}", width, height);
            image = Scalr.resize(image,
                    Scalr.Method.QUALITY,
                    Scalr.Mode.FIT_EXACT,
                    width, height);
        }

        // ── CROP ─────────────────────────────────────────
        if (params.getCrop() != null) {
            TransformRequest.CropParams c = params.getCrop();
            int x = c.getX() != null ? c.getX() : 0;
            int y = c.getY() != null ? c.getY() : 0;
            int w = c.getWidth() != null
                    ? c.getWidth() : image.getWidth();
            int h = c.getHeight() != null
                    ? c.getHeight() : image.getHeight();

            // Make sure we don't crop outside image bounds
            w = Math.min(w, image.getWidth() - x);
            h = Math.min(h, image.getHeight() - y);

            log.debug("Cropping: x={}, y={}, w={}, h={}",
                    x, y, w, h);
            image = Scalr.crop(image, x, y, w, h);
        }

        // ── ROTATE ───────────────────────────────────────
        if (params.getRotate() != null) {
            Scalr.Rotation rotation = switch (params.getRotate()) {
                case 90  -> Scalr.Rotation.CW_90;
                case 180 -> Scalr.Rotation.CW_180;
                case 270 -> Scalr.Rotation.CW_270;
                default  -> null;
            };
            if (rotation != null) {
                log.debug("Rotating {}°", params.getRotate());
                image = Scalr.rotate(image, rotation);
            }
        }

        // ── FLIP (vertical) ──────────────────────────────
        if (Boolean.TRUE.equals(params.getFlip())) {
            log.debug("Flipping vertically");
            image = Scalr.rotate(image, Scalr.Rotation.FLIP_VERT);
        }

        // ── MIRROR (horizontal) ──────────────────────────
        if (Boolean.TRUE.equals(params.getMirror())) {
            log.debug("Mirroring horizontally");
            image = Scalr.rotate(image, Scalr.Rotation.FLIP_HORZ);
        }

        // ── FILTERS ──────────────────────────────────────
        if (params.getFilters() != null) {
            if (Boolean.TRUE.equals(
                    params.getFilters().getGrayscale())) {
                log.debug("Applying grayscale filter");
                image = applyGrayscale(image);
            }
            if (Boolean.TRUE.equals(
                    params.getFilters().getSepia())) {
                log.debug("Applying sepia filter");
                image = applySepia(image);
            }
        }

        // ── WATERMARK ────────────────────────────────────
        if (params.getWatermark() != null
                && !params.getWatermark().isBlank()) {
            log.debug("Adding watermark: {}",
                    params.getWatermark());
            image = applyWatermark(image, params.getWatermark());
        }

        // ── OUTPUT FORMAT + QUALITY ──────────────────────
        String format = params.getFormat() != null
                ? params.getFormat().toLowerCase()
                : getFormatFromContentType(originalContentType);

        double quality = params.getQuality() != null
                ? params.getQuality()
                : 0.9; // 90% quality default

        log.info("Converting to format: {} at quality: {}",
                format, quality);

        // Write final image to bytes
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Thumbnails.of(image)
                .size(image.getWidth(), image.getHeight())
                .outputFormat(format)
                .outputQuality(quality)
                .toOutputStream(out);

        return out.toByteArray();
    }

    // ── GRAYSCALE FILTER ─────────────────────────────────
    private BufferedImage applyGrayscale(BufferedImage src) {
        BufferedImage gray = new BufferedImage(
                src.getWidth(), src.getHeight(),
                BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = gray.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return gray;
    }

    // ── SEPIA FILTER ─────────────────────────────────────
    private BufferedImage applySepia(BufferedImage src) {
        // Convert to RGB first
        BufferedImage out = new BufferedImage(
                src.getWidth(), src.getHeight(),
                BufferedImage.TYPE_INT_RGB);

        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                Color c = new Color(src.getRGB(x, y));
                int r = c.getRed();
                int g = c.getGreen();
                int b = c.getBlue();

                // Sepia formula
                int tr = Math.min(255,
                        (int)(r*0.393 + g*0.769 + b*0.189));
                int tg = Math.min(255,
                        (int)(r*0.349 + g*0.686 + b*0.168));
                int tb = Math.min(255,
                        (int)(r*0.272 + g*0.534 + b*0.131));

                out.setRGB(x, y,
                        new Color(tr, tg, tb).getRGB());
            }
        }
        return out;
    }

    // ── WATERMARK ────────────────────────────────────────
    private BufferedImage applyWatermark(
            BufferedImage src, String text) {

        Graphics2D g = src.createGraphics();
        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Semi-transparent white text
        g.setColor(new Color(255, 255, 255, 150));
        g.setFont(new Font("Arial", Font.BOLD,
                Math.max(20, src.getWidth() / 20)));

        FontMetrics fm = g.getFontMetrics();
        int textWidth = fm.stringWidth(text);

        // Place watermark at bottom right
        int x = src.getWidth() - textWidth - 20;
        int y = src.getHeight() - 20;

        // Draw shadow for readability
        g.setColor(new Color(0, 0, 0, 100));
        g.drawString(text, x + 2, y + 2);

        // Draw actual text
        g.setColor(new Color(255, 255, 255, 180));
        g.drawString(text, x, y);
        g.dispose();

        return src;
    }

    private String getFormatFromContentType(
            String contentType) {
        if (contentType == null) return "jpg";
        return switch (contentType) {
            case "image/png"  -> "png";
            case "image/webp" -> "webp";
            case "image/gif"  -> "gif";
            default           -> "jpg";
        };
    }
}