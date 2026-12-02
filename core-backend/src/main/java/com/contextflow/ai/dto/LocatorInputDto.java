package com.contextflow.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LocatorInputDto {
    @NotNull
    @Min(0)
    private Long charStart;

    @NotNull
    @Min(1)
    private Long charEnd;

    @NotNull
    @Size(max = 32)
    private String prefixAnchor;

    @NotNull
    @Size(max = 32)
    private String suffixAnchor;

    @JsonIgnore
    @AssertTrue(message = "charEnd must exceed charStart.")
    public boolean isRangeValid() {
        return charStart == null || charEnd == null || charEnd > charStart;
    }
}
