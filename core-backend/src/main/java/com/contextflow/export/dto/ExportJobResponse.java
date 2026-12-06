package com.contextflow.export.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Public view of an export job; the storage location is never exposed. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportJobResponse {
    private UUID id;
    private ExportScope exportScope;
    private ExportFormat exportFormat;
    private ExportStatus status;
    private UUID projectId;
    private UUID conversationId;
    private String fileName;
    private Long fileSizeBytes;
    private Instant createdAt;
    private Instant completedAt;
    private Instant expiresAt;
}
