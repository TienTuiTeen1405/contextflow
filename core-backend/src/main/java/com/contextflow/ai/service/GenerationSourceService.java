package com.contextflow.ai.service;

import com.contextflow.ai.repository.GenerateSourceTurn;
import com.contextflow.ai.repository.GenerationJobRepository;
import com.contextflow.common.api.*;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.conversation.service.ConversationScope;
import java.security.MessageDigest;
import java.util.*;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GenerationSourceService {
    private final ConversationScope scope;
    private final GenerationJobRepository jobs;
    private final OperationReceiptService hashing;

    public Sources snapshot(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID target,
            GenerationTask task,
            List<UUID> selected,
            byte[] expected) {
        long revision = 0;
        UUID branch = null;
        UUID chapter = null;
        if (task.isCondense()) {
            branch = target;
            stage = scope.branch(project, conversation, branch, true).getMainStageId();
        } else {
            scope.stage(project, conversation, stage, false);
            if (task == GenerationTask.CHAPTER_SUMMARY_GENERATION) {
                chapter = target;
                revision = jobs.chapterRevision(project, conversation, stage, chapter);
            }
        }
        List<GenerateSourceTurn> turns =
                jobs.sourceTurns(project, conversation, stage, branch, chapter, selected);
        byte[] hash = hashing.canonicalHash(List.of(task.name(), target, revision, turns));
        if (expected != null && !MessageDigest.isEqual(expected, hash)) throw stale();
        if (selected != null && (turns.size() != selected.size() || selected.isEmpty()))
            throw ApiProblem.invalid("Select valid turns belonging to this branch.");
        if (turns.isEmpty())
            throw ApiProblem.invalid("There are no source turns to generate from.");
        return new Sources(stage, revision, turns, hash);
    }

    public static ApiProblem stale() {
        return new ApiProblem(
                ErrorCode.CONFLICT_STALE_REVISION, "The generation sources or draft have changed.");
    }

    @Getter
    @RequiredArgsConstructor
    public static class Sources {
        private final UUID stage;
        private final long revision;
        private final List<GenerateSourceTurn> turns;
        private final byte[] fingerprint;
    }
}
