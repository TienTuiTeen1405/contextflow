package com.contextflow.export.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Evidence of a decision; a deleted source stays listed as UNAVAILABLE. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SotEvidenceExport {
    private String evidenceKind;
    private String displayLabel;
    private String evidenceStatus;
}
