package com.imgservice.auth_service.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // Disable CSRF — not needed for REST APIs using JWT
                .csrf(AbstractHttpConfigurer::disable)

                // Don't create HTTP sessions — JWT handles state
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth
                        // These endpoints are PUBLIC — no token needed
                        .requestMatchers("/auth/register", "/auth/login").permitAll()
                        // Everything else needs authentication
                        .anyRequest().authenticated()
                );

        return http.build();
    }

    // BCryptPasswordEncoder — the industry standard for password hashing
    // strength 12 = 2^12 hashing rounds (slower = harder to brute force)
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}