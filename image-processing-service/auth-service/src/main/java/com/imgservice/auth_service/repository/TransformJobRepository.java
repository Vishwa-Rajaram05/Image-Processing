package com.imgservice.auth_service.repository;

import com.imgservice.auth_service.entity.TransformJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransformJobRepository extends JpaRepository<TransformJob, UUID> {

    List<TransformJob> findByImageId(UUID imageId);

    Optional<TransformJob> findByIdAndUserId(UUID id, UUID userId);

    List<TransformJob> findByUserIdAndStatus(UUID userId,
                                             TransformJob.Status status);

    @Modifying
    @Transactional
    @Query("UPDATE TransformJob j SET j.status = :status " +
            "WHERE j.id = :id")
    void updateStatus(@Param("id") UUID id,
                      @Param("status") TransformJob.Status status);

    @Modifying
    @Transactional
    @Query("UPDATE TransformJob j SET j.status = :status, " +
            "j.resultKey = :resultKey, j.completedAt = :completedAt " +
            "WHERE j.id = :id")
    void updateStatusAndResult(@Param("id") UUID id,
                               @Param("status") TransformJob.Status status,
                               @Param("resultKey") String resultKey,
                               @Param("completedAt") LocalDateTime completedAt);

    @Modifying
    @Transactional
    @Query("UPDATE TransformJob j SET j.status = :status, " +
            "j.errorMessage = :errorMessage, j.completedAt = :completedAt " +
            "WHERE j.id = :id")
    void updateStatusAndError(@Param("id") UUID id,
                              @Param("status") TransformJob.Status status,
                              @Param("errorMessage") String errorMessage,
                              @Param("completedAt") LocalDateTime completedAt);

    void deleteByImageId(UUID imageId);
}