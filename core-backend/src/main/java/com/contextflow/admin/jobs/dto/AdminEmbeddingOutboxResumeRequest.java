package com.contextflow.admin.jobs.dto;

import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminEmbeddingOutboxResumeRequest {
    private UUID projectId;
    private List<String> statuses;
}
