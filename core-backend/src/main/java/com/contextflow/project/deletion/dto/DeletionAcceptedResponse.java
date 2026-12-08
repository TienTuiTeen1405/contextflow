package com.contextflow.project.deletion.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeletionAcceptedResponse {
    private UUID deletionSessionId;
    private UUID jobId;
    private UUID projectId;
    private String status;
}
