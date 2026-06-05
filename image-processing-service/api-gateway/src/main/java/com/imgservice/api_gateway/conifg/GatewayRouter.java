package com.imgservice.api_gateway.conifg;

import com.imgservice.api_gateway.filter.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.*;
import reactor.core.publisher.Mono;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class GatewayRouter {

    private final JwtAuthFilter jwtAuthFilter;

    // WebClient is Spring's reactive HTTP client
    // We use it to forward requests to downstream services
    @Bean
    public WebClient webClient() {
        return WebClient.builder().build();
    }

    @Bean
    public RouterFunction<ServerResponse> routes(WebClient webClient) {
        return RouterFunctions.route()

                // ── AUTH ROUTES (public) ──────────────────────
                .POST("/api/auth/register",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8081/auth/register", false))

                .POST("/api/auth/login",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8081/auth/login", false))

                // ── IMAGE ROUTES (protected) ──────────────────
                .POST("/api/images",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8082/images", true))

                .GET("/api/images",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8082/images", true))

                .GET("/api/images/{id}",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8082/images/" +
                                        request.pathVariable("id"), true))

                .DELETE("/api/images/{id}",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8082/images/" +
                                        request.pathVariable("id"), true))

                // ── TRANSFORM ROUTES (protected) ──────────────
                .POST("/api/images/{id}/transform",
                        request -> forwardTo(request, webClient,
                                "http://localhost:8083/images/" +
                                        request.pathVariable("id") + "/transform", true))

                .build();
    }

    private Mono<ServerResponse> forwardTo(
            ServerRequest request,
            WebClient webClient,
            String targetUrl,
            boolean requiresAuth) {

        // Check JWT for protected routes
        if (requiresAuth) {
            String authHeader = request.headers()
                    .firstHeader("Authorization");

            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return ServerResponse.status(401)
                        .bodyValue("{\"status\":401," +
                                "\"message\":\"Authorization header missing\"}");
            }

            String token = authHeader.substring(7);
            if (!jwtAuthFilter.isTokenValid(token)) {
                return ServerResponse.status(401)
                        .bodyValue("{\"status\":401," +
                                "\"message\":\"Token is invalid or expired\"}");
            }

            // Extract user info from token and add as headers
            String userId = jwtAuthFilter.extractUserId(token);
            String username = jwtAuthFilter.extractUsername(token);

            log.debug("Forwarding to {} for user: {}", targetUrl, username);

            return webClient.method(request.method())
                    .uri(targetUrl)
                    .headers(headers -> {
                        headers.addAll(request.headers().asHttpHeaders());
                        headers.set("X-User-Id", userId);
                        headers.set("X-Username", username);
                    })
                    .body(request.bodyToMono(String.class), String.class)
                    .exchangeToMono(response ->
                            ServerResponse.status(response.statusCode())
                                    .headers(h -> h.addAll(response.headers().asHttpHeaders()))
                                    .body(response.bodyToMono(String.class), String.class)
                    );
        }

        // Public route — forward without auth check
        log.debug("Forwarding public request to: {}", targetUrl);
        return webClient.method(request.method())
                .uri(targetUrl)
                .headers(h -> h.addAll(request.headers().asHttpHeaders()))
                .body(request.bodyToMono(String.class), String.class)
                .exchangeToMono(response ->
                        ServerResponse.status(response.statusCode())
                                .headers(h -> h.addAll(response.headers().asHttpHeaders()))
                                .body(response.bodyToMono(String.class), String.class)
                );
    }
}