package com.contextflow.ai.client;

import com.contextflow.ai.client.InternalStreamPayloads.ProviderDispatchedPayload;
import java.util.UUID;

public interface AiStreamClient {
    InternalStreamOutcome streamChat(
            UUID requestId,
            InternalStreamInput input,
            String decryptedUserApiKey,
            AiStreamListener listener);

    interface AiStreamListener {
        void onDispatched(ProviderDispatchedPayload event);

        void onDelta(String text);
    }
}
