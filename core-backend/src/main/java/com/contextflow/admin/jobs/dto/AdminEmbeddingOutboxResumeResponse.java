package com.contextflow.admin.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminEmbeddingOutboxResumeResponse {
    private final int resumedCount;
    private final List<String> statuses;
    private final UUID projectId;
}
