package com.imgservice.transform_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.imgservice.transform_service.dto.TransformRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CacheService {

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    // Cache TTL — 7 days
    private static final Duration TTL = Duration.ofDays(7);

    // Build a deterministic cache key from imageId + params
    // Same image + same params = same key = same cached result
    public String buildCacheKey(UUID imageId,
                                TransformRequest params) {
        try {
            // Sort params to ensure consistent key
            String paramsJson = objectMapper
                    .writeValueAsString(params);

            return "transform:" + imageId + ":" +
                    Integer.toHexString(paramsJson.hashCode());
        } catch (Exception e) {
            log.warn("Could not build cache key: {}",
                    e.getMessage());
            return "transform:" + imageId + ":" +
                    params.hashCode();
        }
    }

    // Check if result is already cached
    public Optional<String> get(String cacheKey) {
        try {
            String value = redisTemplate.opsForValue()
                    .get(cacheKey);
            if (value != null) {
                log.info("✅ Cache HIT: {}", cacheKey);
                return Optional.of(value);
            }
            log.debug("Cache MISS: {}", cacheKey);
            return Optional.empty();
        } catch (Exception e) {
            // Redis down? Just skip cache, continue normally
            log.warn("Redis unavailable, skipping cache: {}",
                    e.getMessage());
            return Optional.empty();
        }
    }

    public void put(String cacheKey, String resultKey) {
        try {
            redisTemplate.opsForValue()
                    .set(cacheKey, resultKey, TTL);
            log.info("✅ Cached: {} → {}", cacheKey, resultKey);
        } catch (Exception e) {
            log.warn("Redis put failed, continuing without cache: {}",
                    e.getMessage());
        }
    }

    // Remove cached result (when image is deleted)
    public void evict(String cacheKey) {
        try {
            redisTemplate.delete(cacheKey);
            log.debug("Evicted cache: {}", cacheKey);
        } catch (Exception e) {
            log.warn("Redis evict failed: {}", e.getMessage());
        }
    }

    // Remove all cached transforms for an image
    public void evictAllForImage(UUID imageId) {
        try {
            var keys = redisTemplate.keys(
                    "transform:" + imageId + ":*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.info("Evicted {} cache entries for image: {}",
                        keys.size(), imageId);
            }
        } catch (Exception e) {
            log.warn("Redis evict all failed: {}",
                    e.getMessage());
        }
    }
}