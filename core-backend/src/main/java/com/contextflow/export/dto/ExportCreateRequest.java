package com.contextflow.export.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Which data to export. The required IDs depend on {@link ExportScope}. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExportCreateRequest {
    @NotNull private ExportScope exportScope;
    @NotNull private ExportFormat exportFormat;
    private UUID projectId;
    private UUID conversationId;
}
