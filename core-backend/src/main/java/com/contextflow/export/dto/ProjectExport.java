package com.contextflow.export.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Project header shared by every project-scoped export. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectExport {
    private UUID id;
    private String name;
    private String description;
}
