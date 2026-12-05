package com.contextflow.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Data;

@Data
public class BranchCreateRequest {
    @NotNull private UUID anchorTurnId;
    @NotBlank private String title;
}
