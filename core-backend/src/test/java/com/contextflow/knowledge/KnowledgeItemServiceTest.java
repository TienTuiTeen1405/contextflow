package com.contextflow.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.contextflow.knowledge.repository.KnowledgeItemRepository;
import com.contextflow.knowledge.service.impl.KnowledgeItemServiceImpl;
import org.junit.jupiter.api.Test;

class KnowledgeItemServiceTest {
    @Test
    void deriveEmbeddingStatusCoversAllLifecycleStates() {
        assertEquals(
                "NOT_INDEXED", KnowledgeItemRepository.deriveEmbeddingStatus(0, 0, 0, 0, 0, 0, 0));
        assertEquals("INDEXED", KnowledgeItemRepository.deriveEmbeddingStatus(2, 2, 0, 0, 0, 0, 0));
        assertEquals(
                "CONFIGURATION_BLOCKED",
                KnowledgeItemRepository.deriveEmbeddingStatus(2, 1, 0, 0, 1, 0, 0));
        assertEquals(
                "HARD_QUOTA_BLOCKED",
                KnowledgeItemRepository.deriveEmbeddingStatus(2, 1, 0, 0, 0, 1, 0));
        assertEquals("FAILED", KnowledgeItemRepository.deriveEmbeddingStatus(2, 1, 0, 0, 0, 0, 1));
        assertEquals(
                "IN_PROGRESS", KnowledgeItemRepository.deriveEmbeddingStatus(2, 1, 0, 1, 0, 0, 0));
        assertEquals("PENDING", KnowledgeItemRepository.deriveEmbeddingStatus(2, 1, 1, 0, 0, 0, 0));
        assertEquals("PARTIAL", KnowledgeItemRepository.deriveEmbeddingStatus(2, 1, 0, 0, 0, 0, 0));
    }

    @Test
    void deriveTitleFallsBackGracefullyOnBlankOrMultilineSnapshot() {
        assertEquals("Promoted Quote", KnowledgeItemServiceImpl.resolvePromoteTitle("   ", "\n  "));
        assertEquals(
                "Custom Title",
                KnowledgeItemServiceImpl.resolvePromoteTitle("  Custom Title  ", "Ignored body"));
        assertEquals(
                "First line summary",
                KnowledgeItemServiceImpl.resolvePromoteTitle(null, "First line summary\nSecond"));
        String longLine = "a".repeat(120);
        assertEquals(80, KnowledgeItemServiceImpl.resolvePromoteTitle(null, longLine).length());
    }
}
