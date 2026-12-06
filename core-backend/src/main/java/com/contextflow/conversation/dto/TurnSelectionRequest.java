package com.contextflow.conversation.dto;

import jakarta.validation.constraints.*;
import java.util.*;
import lombok.Data;

@Data
public class TurnSelectionRequest {
    @NotEmpty private List<@NotNull UUID> turnIds;
}
