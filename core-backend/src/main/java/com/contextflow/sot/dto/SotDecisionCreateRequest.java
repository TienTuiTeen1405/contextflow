package com.contextflow.sot.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SotDecisionCreateRequest {
    @NotNull private Boolean userConfirmed;
    @NotBlank private String title;
    @NotBlank private String scopeDescription;
    @NotBlank private String decisionContent;
    @NotBlank private String rationale;
    @NotEmpty @Valid private List<SotEvidenceInput> evidences;
}
