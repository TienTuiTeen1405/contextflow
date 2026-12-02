package com.contextflow.sot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SotEvidenceInput {
    @NotBlank private String evidenceKind;
    @NotNull private UUID evidenceSourceId;
    private String displayLabel;
}
