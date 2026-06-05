package com.imgservice.auth_service.service;

import com.imgservice.auth_service.dto.AuthResponse;
import com.imgservice.auth_service.dto.LoginRequest;
import com.imgservice.auth_service.dto.RegisterRequest;
import com.imgservice.auth_service.entity.User;
import com.imgservice.auth_service.exception.ConflictException;
import com.imgservice.auth_service.exception.ResourceNotFoundException;
import com.imgservice.auth_service.repository.UserRepository;
import com.imgservice.auth_service.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        log.info("Registering new user: {}", request.getUsername());

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ConflictException(
                    "Username '" + request.getUsername() + "' is already taken");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException(
                    "Email '" + request.getEmail() + "' is already registered");
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered with ID: {}", savedUser.getId());

        // Now we generate a JWT immediately on register too
        String token = jwtService.generateToken(savedUser);

        return AuthResponse.builder()
                .userId(savedUser.getId())
                .username(savedUser.getUsername())
                .email(savedUser.getEmail())
                .token(token)
                .tokenType("Bearer")
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        log.info("Login attempt for username: {}", request.getUsername());

        // Step 1: Find user by username
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Invalid username or password"));

        // Step 2: Compare submitted password with BCrypt hash in DB
        // passwordEncoder.matches("hello123", "$2a$12$...") → true/false
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            // IMPORTANT: same error message as "user not found"
            // This prevents attackers from knowing if username exists
            throw new ResourceNotFoundException("Invalid username or password");
        }

        // Step 3: Generate JWT token
        String token = jwtService.generateToken(user);
        log.info("User {} logged in successfully", user.getUsername());

        return AuthResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .token(token)
                .tokenType("Bearer")
                .build();
    }
}