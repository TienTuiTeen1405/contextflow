package com.contextflow.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatCreateRequest {
    @NotNull private UUID projectId;
    @NotNull private UUID conversationId;
    @NotNull private UUID mainStageId;
    private UUID subBranchId;

    @NotEmpty @Valid @Builder.Default
    private List<ContentBlockInput> userContentBlocks = new ArrayList<>();

    @Valid @Builder.Default private List<QuoteInputDto> quotes = new ArrayList<>();

    @Valid @Builder.Default private List<MainReferenceInputDto> mainReferences = new ArrayList<>();
}
