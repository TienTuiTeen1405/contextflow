package com.contextflow.project.deletion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
public class DeletionKnowledgeUnitInput {
    @NotBlank
    @Size(max = 200)
    private String title;

    @NotBlank private String content;
}
