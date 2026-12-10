package com.contextflow.project.deletion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmDeletionKnowledgeRequest {
    @NotEmpty
    @Size(max = 20)
    @Valid
    private List<DeletionKnowledgeUnitInput> items;
}
