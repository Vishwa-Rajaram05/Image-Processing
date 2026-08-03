package com.imgservice.image_service.repository;

import com.imgservice.image_service.entity.Image;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ImageRepository extends JpaRepository<Image, UUID> {

    Page<Image> findByUser_Id(UUID userId, Pageable pageable);

    Optional<Image> findByIdAndUser_Id(UUID id, UUID userId);

    long countByUser_Id(UUID userId);
}
