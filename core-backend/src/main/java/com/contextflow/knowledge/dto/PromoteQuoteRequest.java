package com.contextflow.knowledge.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PromoteQuoteRequest {
    @NotNull private Boolean userConfirmed;
    private String title;
}
