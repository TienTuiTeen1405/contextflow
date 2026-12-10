package com.contextflow.ai.dto;

import com.contextflow.conversation.dto.ReferenceGranularity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MainReferenceInputDto {
    @NotNull private ReferenceGranularity granularity;
    @NotNull private UUID targetStageId;
    private UUID targetChapterId;
    private UUID targetTurnId;

    @JsonIgnore
    @AssertTrue(message = "Invalid target ids for granularity.")
    public boolean isTargetValid() {
        if (granularity == null) {
            return false;
        }
        return switch (granularity) {
            case STAGE -> targetChapterId == null && targetTurnId == null;
            case CHAPTER -> targetChapterId != null && targetTurnId == null;
            case TURN -> targetChapterId == null && targetTurnId != null;
        };
    }
}
