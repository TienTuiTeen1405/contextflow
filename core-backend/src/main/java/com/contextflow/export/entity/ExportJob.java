package com.contextflow.export.entity;

import com.contextflow.export.dto.ExportFormat;
import com.contextflow.export.dto.ExportScope;
import com.contextflow.export.dto.ExportStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "export_jobs", schema = "contextflow")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ExportJob {
    @Id private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID userId;

    @Column(updatable = false)
    private UUID projectId;

    @Column(updatable = false)
    private UUID conversationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ExportScope exportScope;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ExportFormat exportFormat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExportStatus status;

    /** Set while a file may exist on the server; cleared once the file is removed. */
    private String storageObjectKey;

    private Long fileSizeBytes;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant completedAt;
    private Instant expiresAt;
}
