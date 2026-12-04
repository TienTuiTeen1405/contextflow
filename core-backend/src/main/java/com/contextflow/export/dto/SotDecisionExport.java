package com.contextflow.export.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One ACTIVE or SUPERSEDED Source of Truth decision. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SotDecisionExport {
    private UUID id;
    private String title;
    private String scopeDescription;
    private String decisionContent;
    private String rationale;
    private String status;
    private UUID supersedesDecisionId;
    private UUID supersededByDecisionId;
    private Instant confirmedAt;
    private List<SotEvidenceExport> evidences;
}
