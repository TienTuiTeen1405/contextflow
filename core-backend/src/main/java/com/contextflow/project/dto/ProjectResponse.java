package com.contextflow.project.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectResponse {
    private UUID id;
    private String name;
    private String description;
    private boolean projectIntelligenceEnabled;
    private ProjectStatus status;
    private Instant createdAt;
    private Instant updatedAt;
}
