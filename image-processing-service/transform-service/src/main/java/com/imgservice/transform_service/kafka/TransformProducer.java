package com.imgservice.transform_service.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.imgservice.transform_service.dto.TransformJobMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransformProducer {

    public static final String TOPIC =
            "image-transform-requests";

    // Now uses String template
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void publish(TransformJobMessage message) {
        log.info("Publishing job: {}", message.getJobId());
        try {
            // Serialize to JSON string manually
            String json = objectMapper
                    .writeValueAsString(message);

            log.debug("Kafka message: {}", json);

            var future = kafkaTemplate.send(
                    TOPIC,
                    message.getImageId().toString(),
                    json
            );

            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Kafka send failed: {}",
                            ex.getMessage());
                } else {
                    log.info("Kafka send success: " +
                                    "partition={}, offset={}",
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });

            // Wait to catch immediate errors
            future.get();

        } catch (Exception e) {
            log.error("Failed to publish: {}", e.getMessage(), e);
            throw new RuntimeException(
                    "Kafka publish failed: " + e.getMessage(), e);
        }
    }
}