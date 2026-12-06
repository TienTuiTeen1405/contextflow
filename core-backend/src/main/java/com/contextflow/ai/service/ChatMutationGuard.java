package com.contextflow.ai.service;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatMutationGuard {
    private final JdbcTemplate jdbc;

    public void requireRouteIdle(UUID projectId, UUID stageId, UUID branchId) {
        if (Boolean.TRUE.equals(
                jdbc.queryForObject(
                        """
                        SELECT EXISTS (SELECT 1 FROM contextflow.ai_requests WHERE project_id = ? AND main_stage_id = ?
                            AND sub_branch_id IS NOT DISTINCT FROM CAST(? AS uuid) AND status IN ('ACCEPTED','IN_PROGRESS'))
                        """,
                        Boolean.class,
                        projectId,
                        stageId,
                        branchId))) {
            throw new ApiProblem(ErrorCode.CHAT_REQUEST_IN_PROGRESS, "Route has an active chat.");
        }
    }

    public void requireConversationIdle(UUID conversationId) {
        if (Boolean.TRUE.equals(
                jdbc.queryForObject(
                        """
                        SELECT EXISTS (SELECT 1 FROM contextflow.ai_requests
                          WHERE conversation_id = ? AND status IN ('ACCEPTED','IN_PROGRESS'))
                        """,
                        Boolean.class,
                        conversationId))) {
            throw new ApiProblem(
                    ErrorCode.CHAT_REQUEST_IN_PROGRESS, "Conversation has an active chat.");
        }
    }
}
