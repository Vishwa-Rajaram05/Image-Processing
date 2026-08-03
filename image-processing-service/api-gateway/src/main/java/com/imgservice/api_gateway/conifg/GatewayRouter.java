package com.imgservice.api_gateway.conifg;

import com.imgservice.api_gateway.filter.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.http.codec.multipart.Part;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.util.List;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class GatewayRouter {

    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public WebClient webClient() {
        return WebClient.builder()
                .codecs(configurer -> configurer
                        .defaultCodecs()
                        .maxInMemorySize(10 * 1024 * 1024))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> routes(WebClient webClient) {
        return RouterFunctions.route()

                // ── AUTH ROUTES ───────────────────────────────
                .POST("/api/auth/register",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8081/auth/register", false))

                .POST("/api/auth/login",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8081/auth/login", false))

                // ── TRANSFORM ROUTES (more specific — must be FIRST)
                .POST("/api/images/{id}/transform",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8083/images/"
                                        + request.pathVariable("id")
                                        + "/transform", true))

                .GET("/api/images/{id}/jobs/{jobId}",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8083/images/"
                                        + request.pathVariable("id")
                                        + "/jobs/"
                                        + request.pathVariable("jobId"), true))

                .GET("/api/images/{id}/jobs",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8083/images/"
                                        + request.pathVariable("id")
                                        + "/jobs", true))

                // ── IMAGE ROUTES (general — must be AFTER transform)
                .POST("/api/images",
                        request -> proxyMultipart(request, webClient,
                                "http://localhost:8082/images"))

                .GET("/api/images",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8082/images"
                                        + buildQueryString(request), true))

                .GET("/api/images/{id}",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8082/images/"
                                        + request.pathVariable("id"), true))

                .DELETE("/api/images/{id}",
                        request -> proxyJson(request, webClient,
                                "http://localhost:8082/images/"
                                        + request.pathVariable("id"), true))

                .build();
    }

    // ── MULTIPART PROXY (for file uploads) ───────────────
    private Mono<ServerResponse> proxyMultipart(
            ServerRequest request,
            WebClient webClient,
            String targetUrl) {

        String authHeader = request.headers()
                .firstHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ServerResponse.status(401)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue("{\"status\":401,"
                            + "\"message\":\"Authorization header missing\"}");
        }

        String token = authHeader.substring(7);
        if (!jwtAuthFilter.isTokenValid(token)) {
            return ServerResponse.status(401)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue("{\"status\":401,"
                            + "\"message\":\"Token is invalid or expired\"}");
        }

        String userId = jwtAuthFilter.extractUserId(token);
        String username = jwtAuthFilter.extractUsername(token);
        log.debug("Proxying multipart for user: {}", username);

        return request.multipartData()
                .flatMap(multipartData -> {
                    // Get the file part
                    List<Part> fileParts = multipartData.get("file");
                    if (fileParts == null || fileParts.isEmpty()) {
                        return ServerResponse.status(400)
                                .contentType(MediaType.APPLICATION_JSON)
                                .bodyValue("{\"status\":400,"
                                        + "\"message\":\"file part is missing\"}");
                    }

                    Part filePart = fileParts.get(0);
                    String filename = (filePart instanceof FilePart fp)
                            ? fp.filename() : "upload";
                    String contentType = filePart.headers()
                            .getContentType() != null
                            ? filePart.headers().getContentType().toString()
                            : "application/octet-stream";

                    // Collect all bytes from the file part
                    return DataBufferUtils.join(filePart.content())
                            .flatMap(dataBuffer -> {
                                byte[] bytes = new byte[dataBuffer.readableByteCount()];
                                dataBuffer.read(bytes);
                                DataBufferUtils.release(dataBuffer);

                                // Rebuild multipart with raw bytes
                                MultipartBodyBuilder builder =
                                        new MultipartBodyBuilder();
                                builder.part("file",
                                                new ByteArrayResource(bytes) {
                                                    @Override
                                                    public String getFilename() {
                                                        return filename;
                                                    }
                                                })
                                        .contentType(MediaType.parseMediaType(contentType));

                                return webClient.post()
                                        .uri(targetUrl)
                                        .header("X-User-Id", userId)
                                        .header("X-Username", username)
                                        .contentType(MediaType.MULTIPART_FORM_DATA)
                                        .body(BodyInserters.fromMultipartData(
                                                builder.build()))
                                        // Use exchangeToMono instead
                                        .exchangeToMono(clientResponse ->
                                                clientResponse.bodyToMono(byte[].class)
                                                        .defaultIfEmpty(new byte[0])
                                                        .flatMap(body ->
                                                                ServerResponse
                                                                        .status(clientResponse.statusCode())
                                                                        .headers(h -> {
                                                                            MediaType ct = clientResponse
                                                                                    .headers().contentType()
                                                                                    .orElse(MediaType.APPLICATION_JSON);
                                                                            h.setContentType(ct);
                                                                        })
                                                                        .bodyValue(body)
                                                        )
                                        );
                            });
                });
    }

    // ── JSON PROXY (for regular requests) ────────────────
    private Mono<ServerResponse> proxyJson(
            ServerRequest request,
            WebClient webClient,
            String targetUrl,
            boolean requiresAuth) {

        if (requiresAuth) {
            String authHeader = request.headers()
                    .firstHeader("Authorization");

            if (authHeader == null
                    || !authHeader.startsWith("Bearer ")) {
                return ServerResponse.status(401)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"status\":401,"
                                + "\"message\":\"Authorization header missing\"}");
            }

            String token = authHeader.substring(7);
            if (!jwtAuthFilter.isTokenValid(token)) {
                return ServerResponse.status(401)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{\"status\":401,"
                                + "\"message\":\"Token is invalid or expired\"}");
            }

            String userId = jwtAuthFilter.extractUserId(token);
            String username = jwtAuthFilter.extractUsername(token);

            log.debug("Routing to {} for user: {}", targetUrl, username);

            return webClient
                    .method(request.method())
                    .uri(targetUrl)
                    .headers(headers -> {
                        request.headers().asHttpHeaders()
                                .forEach((key, values) -> {
                                    if (!key.equalsIgnoreCase(
                                            HttpHeaders.CONTENT_LENGTH)) {
                                        headers.addAll(key, values);
                                    }
                                });
                        headers.set("X-User-Id", userId);
                        headers.set("X-Username", username);
                    })
                    .body(request.bodyToMono(byte[].class), byte[].class)
                    // exchangeToMono handles ALL status codes including 4xx/5xx
                    // retrieve() throws exception on 4xx/5xx — that's why we get 500
                    .exchangeToMono(clientResponse ->
                            clientResponse.bodyToMono(byte[].class)
                                    .defaultIfEmpty(new byte[0])
                                    .flatMap(body ->
                                            ServerResponse
                                                    .status(clientResponse.statusCode())
                                                    .headers(h -> {
                                                        MediaType ct = clientResponse
                                                                .headers().contentType()
                                                                .orElse(MediaType.APPLICATION_JSON);
                                                        h.setContentType(ct);
                                                    })
                                                    .bodyValue(body)
                                    )
                    );
        }

        // Public route
        log.debug("Routing public request to: {}", targetUrl);
        return webClient
                .method(request.method())
                .uri(targetUrl)
                .headers(headers ->
                        request.headers().asHttpHeaders()
                                .forEach((key, values) -> {
                                    if (!key.equalsIgnoreCase(
                                            HttpHeaders.CONTENT_LENGTH)) {
                                        headers.addAll(key, values);
                                    }
                                })
                )
                .body(request.bodyToMono(byte[].class), byte[].class)
                .exchangeToMono(clientResponse ->
                        clientResponse.bodyToMono(byte[].class)
                                .defaultIfEmpty(new byte[0])
                                .flatMap(body ->
                                        ServerResponse
                                                .status(clientResponse.statusCode())
                                                .headers(h -> {
                                                    MediaType ct = clientResponse
                                                            .headers().contentType()
                                                            .orElse(MediaType.APPLICATION_JSON);
                                                    h.setContentType(ct);
                                                })
                                                .bodyValue(body)
                                )
                );
    }

    private String buildQueryString(ServerRequest request) {
        String query = request.uri().getRawQuery();
        return (query != null && !query.isEmpty())
                ? "?" + query : "";
    }
}