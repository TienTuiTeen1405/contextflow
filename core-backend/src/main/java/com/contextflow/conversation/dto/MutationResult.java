package com.contextflow.conversation.dto;

import java.util.*;
import lombok.Data;

@Data
public class MutationResult {
    private UUID id;
    private List<UUID> knowledgeItemIds;
}
