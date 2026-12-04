package com.contextflow.export.repository;

import com.contextflow.export.dto.ExportStatus;
import com.contextflow.export.entity.ExportJob;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface ExportJobRepository extends JpaRepository<ExportJob, UUID> {
    Optional<ExportJob> findByIdAndUserId(UUID id, UUID userId);

    /** Publishes a generated file, unless the job was closed in the meantime. */
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query(
            """
            UPDATE ExportJob j
            SET j.status = com.contextflow.export.dto.ExportStatus.COMPLETED,
                j.fileSizeBytes = :fileSizeBytes,
                j.completedAt = :completedAt,
                j.expiresAt = :expiresAt
            WHERE j.id = :id
              AND j.status = com.contextflow.export.dto.ExportStatus.PROCESSING
            """)
    int complete(
            @Param("id") UUID id,
            @Param("fileSizeBytes") long fileSizeBytes,
            @Param("completedAt") Instant completedAt,
            @Param("expiresAt") Instant expiresAt);

    /** Records that the job no longer has a file on the server. */
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query(
            """
            UPDATE ExportJob j
            SET j.status = :status, j.storageObjectKey = NULL
            WHERE j.id = :id
              AND j.storageObjectKey IS NOT NULL
            """)
    int closeWithoutFile(@Param("id") UUID id, @Param("status") ExportStatus status);

    /**
     * Jobs whose file must leave the server: past their deadline, owned by a Project that is being
     * deleted, or abandoned while processing.
     */
    @Query(
            nativeQuery = true,
            value =
                    """
                    SELECT j.*
                    FROM contextflow.export_jobs j
                    LEFT JOIN contextflow.projects p ON p.id = j.project_id
                    WHERE j.storage_object_key IS NOT NULL
                      AND (j.expires_at <= :now
                           OR p.status IN ('DELETING', 'DELETED')
                           OR (j.completed_at IS NULL AND j.created_at <= :abandonedBefore))
                    ORDER BY j.created_at, j.id
                    """)
    List<ExportJob> findPurgeable(
            @Param("now") Instant now, @Param("abandonedBefore") Instant abandonedBefore);
}
