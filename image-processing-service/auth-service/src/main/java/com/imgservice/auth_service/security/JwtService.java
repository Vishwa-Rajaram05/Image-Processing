package com.imgservice.auth_service.security;

import com.imgservice.auth_service.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

@Service
@Slf4j
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    // Generate a JWT token for a user after successful login
    public String generateToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                // subject = who this token belongs to (userId)
                .subject(user.getId().toString())
                // extra claims we embed inside the token
                .claim("username", user.getUsername())
                .claim("email", user.getEmail())
                .issuedAt(now)
                .expiration(expiry)
                // sign with our secret key so nobody can fake a token
                .signWith(getSignKey())
                .compact();
    }

    // Validate token and extract all claims from it
    public Claims validateAndExtract(String token) {
        return Jwts.parser()
                .verifyWith(getSignKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // Extract just the userId from a token
    public UUID extractUserId(String token) {
        Claims claims = validateAndExtract(token);
        return UUID.fromString(claims.getSubject());
    }

    // Extract username from a token
    public String extractUsername(String token) {
        Claims claims = validateAndExtract(token);
        return claims.get("username", String.class);
    }

    // Check if token is valid without throwing exception
    public boolean isTokenValid(String token) {
        try {
            validateAndExtract(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            return false;
        }
    }

    // Build the signing key from our secret
    private SecretKey getSignKey() {
        // Secret must be Base64 encoded in application.yml
        byte[] keyBytes = java.util.Base64.getDecoder().decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}