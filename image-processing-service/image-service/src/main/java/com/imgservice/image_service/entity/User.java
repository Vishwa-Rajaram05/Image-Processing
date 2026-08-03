package com.imgservice.image_service.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")  // maps to the "users" table in PostgreSQL
@Data                   // Lombok: generates getters, setters, toString, equals, hashCode
@Builder                // Lombok: lets you do User.builder().username("alice").build()
@NoArgsConstructor      // Lombok: generates empty constructor (JPA needs this)
@AllArgsConstructor     // Lombok: generates constructor with all fields
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(unique = true, nullable = false, length = 50)
    private String username;

    @Column(unique = true, nullable = false, length = 100)
    private String email;

    // NEVER store plain text password — always BCrypt hashed
    @Column(nullable = false)
    private String password;

    @CreationTimestamp  // automatically set when row is inserted
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp    // automatically updated when row changes
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
