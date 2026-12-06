package com.contextflow.conversation.service;

import com.contextflow.conversation.dto.*;
import java.util.List;
import java.util.UUID;

public interface ChapterService {
    ChapterView create(UUID project, UUID conversation, UUID stage, ChapterCreateRequest req);

    ChapterView edit(
            UUID project, UUID conversation, UUID stage, UUID chapter, ChapterEditRequest req);

    void refreshAfterMove(UUID project, List<UUID> ids);

    UUID createDraft(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID chapter,
            long sourceRevision,
            String text);

    SummaryApprovalView approve(
            UUID project, UUID conversation, UUID stage, UUID chapter, UUID summary, String text);
}
