package com.contextflow.conversation.dto;

import jakarta.validation.constraints.*;
import java.util.*;
import lombok.Data;

@Data
public class RetroactiveBranchRequest {
    @NotNull private UUID anchorTurnId;
    @NotEmpty private List<@NotNull UUID> turnIds;
    @NotBlank private String title;
    private String fingerprint;
}
