package com.contextflow.ai.service;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ChatRequestAcceptedEvent {
    private final UUID requestId;
}
