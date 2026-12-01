package com.contextflow.context.port;

import com.contextflow.context.dto.IntentContextDto;

/** Extension port for plugging deterministic query intent resolution into Context Compiler. */
public interface IntentResolutionPort {
    IntentContextDto resolve(String queryText, IntentContextDto supplied);
}
