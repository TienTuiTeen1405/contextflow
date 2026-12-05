package com.contextflow.conversation.dto;

import java.util.*;
import lombok.Data;

@Data
public class RetroactivePreview {
    private UUID anchorTurnId;
    private List<UUID> turnIds;
    private String title;
    private String fingerprint;
}
