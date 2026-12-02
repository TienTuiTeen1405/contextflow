package com.contextflow.ai.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelResultResponse {
    private UUID requestId;
    private String status;
    private boolean alreadyTerminal;
}
