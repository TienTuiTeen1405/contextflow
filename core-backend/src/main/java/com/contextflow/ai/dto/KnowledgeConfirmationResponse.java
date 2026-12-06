package com.contextflow.ai.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class KnowledgeConfirmationResponse {
    private UUID knowledgeItemId;
}
