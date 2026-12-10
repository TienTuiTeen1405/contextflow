package com.contextflow.knowledge.chunking;

import static org.junit.jupiter.api.Assertions.*;

import com.contextflow.knowledge.dto.KnowledgeChunkDraft;
import com.contextflow.knowledge.dto.TurnContentBlockDto;
import com.contextflow.knowledge.dto.TurnIngestionRequest;
import com.contextflow.knowledge.dto.TurnQuoteExclusionDto;
import com.contextflow.knowledge.worker.TokenBucketTpmLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class KnowledgeChunkerAndFilterTest {
    private final PreChunkingFilter filter = new PreChunkingFilter();
    private final KnowledgeChunker chunker = new KnowledgeChunker();

    @Test
    void preChunkingFilterExcludesUnmergedSubBranchQuotesAndKeepsNormalQuotes() {
        TurnIngestionRequest req =
                TurnIngestionRequest.builder()
                        .projectId(UUID.randomUUID())
                        .turnId(UUID.randomUUID())
                        .userContentBlocks(
                                List.of(
                                        TurnContentBlockDto.textBlock("So sánh "),
                                        TurnContentBlockDto.quoteRefBlock("q_sub"),
                                        TurnContentBlockDto.textBlock(" và "),
                                        TurnContentBlockDto.quoteRefBlock("q_main")))
                        .quoteSnapshots(
                                List.of(
                                        TurnQuoteExclusionDto.builder()
                                                .quoteRefId("q_sub")
                                                .snapshotText("SECRET_SUB_BRANCH_UNMERGED_TEXT")
                                                .excludeFromAutoKb(true)
                                                .build(),
                                        TurnQuoteExclusionDto.builder()
                                                .quoteRefId("q_main")
                                                .snapshotText("INCLUDED_MAIN_QUOTE_TEXT")
                                                .excludeFromAutoKb(false)
                                                .build()))
                        .assistantText("Kết luận chính thức cho tuyến Main.")
                        .build();

        PreChunkingFilter.FilteredTurnContent result = filter.filter(req);
        assertEquals(1, result.getExcludedQuoteCount());
        assertFalse(result.getProjectedContent().contains("SECRET_SUB_BRANCH_UNMERGED_TEXT"));
        assertTrue(result.getProjectedContent().contains("INCLUDED_MAIN_QUOTE_TEXT"));
        assertTrue(result.getProjectedContent().contains("Kết luận chính thức cho tuyến Main."));
    }

    @Test
    void chunkerSplitsLongContentInto500To800TokenChunksAndExtractsTechnicalTerms() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 18; i++) {
            sb.append("Đoạn kiến trúc số ")
                    .append(i)
                    .append(
                            " mô tả chi tiết quyết định CF-DEC-038 cho bảng embedding_outbox và lớp EmbeddingOutboxWorker gọi /internal/v1/ai/embeddings với cấu hình `output_dimensionality=1536`. ")
                    .append(
                            "Nội dung bổ sung nhằm kiểm chứng việc chia đoạn theo ngưỡng 500-800 tokens không làm đứt gãy ngữ nghĩa tiếng Việt.\n\n");
        }
        sb.append(
                "```sql\nSELECT * FROM contextflow.embedding_outbox WHERE status = 'PENDING';\n```");

        List<KnowledgeChunkDraft> chunks = chunker.chunk(sb.toString());
        assertTrue(chunks.size() >= 2, "Expected multiple chunks for long document");
        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeChunkDraft chunk = chunks.get(i);
            assertEquals(i, chunk.getChunkIndex());
            assertTrue(
                    chunk.getEstimatedTokens() <= KnowledgeChunker.MAX_CHUNK_TOKENS,
                    "Chunk exceeded max token ceiling: " + chunk.getEstimatedTokens());
            assertFalse(chunk.getContent().isBlank());
        }

        List<String> firstTerms = chunks.getFirst().getTechnicalTerms();
        assertTrue(firstTerms.contains("CF-DEC-038"));
        assertTrue(firstTerms.contains("embedding_outbox"));
        assertTrue(firstTerms.contains("EmbeddingOutboxWorker"));
        assertTrue(firstTerms.contains("/internal/v1/ai/embeddings"));
    }

    @Test
    void tokenBucketTpmLimiterThrottlesAndRefillsDeterministically() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-11-28T00:00:00Z"));
        Clock mutableClock =
                new Clock() {
                    @Override
                    public java.time.ZoneId getZone() {
                        return ZoneOffset.UTC;
                    }

                    @Override
                    public Clock withZone(java.time.ZoneId zone) {
                        return this;
                    }

                    @Override
                    public Instant instant() {
                        return now.get();
                    }
                };

        TokenBucketTpmLimiter limiter = new TokenBucketTpmLimiter(1000, mutableClock);
        assertTrue(limiter.tryConsume(700));
        assertFalse(limiter.tryConsume(500));
        assertTrue(limiter.estimateWaitDuration(500).compareTo(Duration.ZERO) > 0);

        // Advance 30s -> refills 500 tokens -> 300 + 500 = 800 available
        now.set(now.get().plusSeconds(30));
        assertTrue(limiter.tryConsume(500));
    }

    @Test
    void chunkerCapsOverlapAtEightyTokensAndEnforcesStrict800TokenCeilingForLargeParagraphs() {
        String p1 = ("alpha ".repeat(400)).trim(); // 2,400 chars = 600 tokens
        String p2 = ("bravo ".repeat(400)).trim(); // 2,400 chars = 600 tokens
        String p3 = ("charlie ".repeat(380)).trim(); // 3,040 chars = 760 tokens
        String p4 = ("delta ".repeat(506)).trim(); // ~3,036 chars = 759 tokens
        String document = p1 + "\n\n" + p2 + "\n\n" + p3 + "\n\n" + p4;

        List<KnowledgeChunkDraft> chunks = chunker.chunk(document);
        assertEquals(4, chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeChunkDraft draft = chunks.get(i);
            assertEquals(i, draft.getChunkIndex());
            assertTrue(
                    draft.getEstimatedTokens() <= KnowledgeChunker.MAX_CHUNK_TOKENS,
                    "Chunk " + i + " exceeded 800 tokens: " + draft.getEstimatedTokens());
        }

        // Chunk 1 should carry only <= 80 overlap tokens from p1 (not all 600 tokens)
        String chunk1 = chunks.get(1).getContent();
        assertTrue(chunk1.endsWith(p2));
        String overlapPrefix = chunk1.substring(0, chunk1.length() - ("\n\n" + p2).length()).trim();
        assertTrue(chunker.estimateTokens(overlapPrefix) <= KnowledgeChunker.OVERLAP_TOKENS);
        assertTrue(chunker.estimateTokens(overlapPrefix) > 0);
    }

    @Test
    void chunkerNeverSplitsFencedCodeBlockForOverlapAndFlushesBeforeOversizedUnit() {
        String lead = ("intro ".repeat(300)).trim(); // 1,800 chars = 450 tokens
        String codeBlock =
                "```java\n"
                        + ("int counter = 1;\n".repeat(70))
                        + "System.out.println(counter);\n```"; // ~305 tokens
        String oversized = ("oversized ".repeat(450)).trim(); // 4,500 chars = 1,125 tokens > 800
        String after = ("trailing ".repeat(200)).trim(); // ~450 tokens

        String document = lead + "\n\n" + codeBlock + "\n\n" + oversized + "\n\n" + after;
        List<KnowledgeChunkDraft> chunks = chunker.chunk(document);
        assertTrue(chunks.size() >= 3);

        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeChunkDraft draft = chunks.get(i);
            assertEquals(i, draft.getChunkIndex());
            assertTrue(
                    draft.getEstimatedTokens() <= KnowledgeChunker.MAX_CHUNK_TOKENS,
                    "Chunk " + i + " exceeded 800 tokens: " + draft.getEstimatedTokens());
            long fenceCount =
                    draft.getContent()
                            .lines()
                            .filter(line -> line.trim().startsWith("```"))
                            .count();
            assertEquals(0, fenceCount % 2, "Unclosed fenced code block in chunk " + i);
        }

        // Also verify a trailing fenced code block > 80 tokens does not leak partially into next
        // chunk
        String docWithCodeFollowUp = lead + "\n\n" + codeBlock + "\n\n" + after;
        List<KnowledgeChunkDraft> followUpChunks = chunker.chunk(docWithCodeFollowUp);
        assertEquals(2, followUpChunks.size());
        assertTrue(followUpChunks.get(0).getContent().contains(codeBlock));
        assertEquals(after, followUpChunks.get(1).getContent());
        assertTrue(followUpChunks.get(1).getEstimatedTokens() <= KnowledgeChunker.MAX_CHUNK_TOKENS);
    }
}
