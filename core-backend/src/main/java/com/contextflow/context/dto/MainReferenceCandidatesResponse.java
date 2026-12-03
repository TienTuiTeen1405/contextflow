package com.contextflow.context.dto;

import java.util.List;
import java.util.UUID;

public record MainReferenceCandidatesResponse(
        UUID projectId, UUID conversationId, List<MainReferenceStageCandidateResponse> stages) {}
