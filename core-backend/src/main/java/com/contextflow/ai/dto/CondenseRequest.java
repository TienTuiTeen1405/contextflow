package com.contextflow.ai.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import lombok.Data;

@Data
public class CondenseRequest {
    public enum Mode {
        CHERRY_PICK,
        ALL
    }

    @NotNull private Mode mode;
    private List<@NotNull UUID> turnIds;
}
