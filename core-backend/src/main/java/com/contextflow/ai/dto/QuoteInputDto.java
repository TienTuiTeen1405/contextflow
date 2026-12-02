package com.contextflow.ai.dto;

import com.contextflow.conversation.dto.QuoteSourceKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuoteInputDto {
    @NotBlank
    @Size(min = 1, max = 64)
    private String quoteRefId;

    @NotNull private QuoteSourceKind sourceKind;
    @NotNull private UUID sourceId;
    @NotBlank private String sourceRevision;
    @NotNull @Valid private LocatorInputDto locator;

    @NotBlank
    @Pattern(regexp = "^[0-9a-f]{64}$")
    private String contentHashSha256Hex;

    @NotNull private String snapshotText;
}
