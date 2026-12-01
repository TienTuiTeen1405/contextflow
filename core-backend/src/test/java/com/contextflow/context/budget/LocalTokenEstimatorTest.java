package com.contextflow.context.budget;

import static org.junit.jupiter.api.Assertions.*;

import com.contextflow.context.dto.ContentBlockDto;
import com.contextflow.context.dto.ContextSourceItemDto;
import com.contextflow.context.dto.ContinuityTurnDto;
import com.contextflow.context.dto.CurrentUserRequestDto;
import com.contextflow.context.dto.DegradedComponentDto;
import com.contextflow.context.dto.DegradedComponentStatus;
import com.contextflow.context.dto.DegradedComponentType;
import com.contextflow.context.dto.EvidenceSufficiency;
import com.contextflow.context.dto.ExplicitReferenceItemDto;
import com.contextflow.context.dto.HistoricalQuoteDto;
import com.contextflow.context.dto.InstructionItemDto;
import com.contextflow.context.dto.IntelligenceBackgroundDto;
import com.contextflow.context.dto.IntelligenceContextDto;
import com.contextflow.context.dto.IntelligenceInstructionsDto;
import com.contextflow.context.dto.IntentContextDto;
import com.contextflow.context.dto.KnowledgeAndEvidenceDto;
import com.contextflow.context.dto.PromptEnvelopeDto;
import com.contextflow.context.dto.ResponseInstructionsDto;
import com.contextflow.context.dto.RetrievalStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LocalTokenEstimatorTest {
    private final LocalTokenEstimator estimator = new LocalTokenEstimator(new ObjectMapper());

    @Test
    void appliesExactOnePointOneFiveSafetyMultiplier() {
        String fourThousandAscii = "a".repeat(4_000);
        int raw = estimator.estimateRawTokens(fourThousandAscii);
        int safe = estimator.estimateTokens(fourThousandAscii);

        assertEquals(1_000, raw);
        assertEquals(1_150, safe);
        assertEquals(0, estimator.estimateTokens(""));
        assertEquals(0, estimator.estimateTokens(null));
    }

    @Test
    void scalesConservativelyForVietnameseUtf8Text() {
        String vietnamese = "Quyết định kiến trúc PostgreSQL 16 với pgvector. ";
        int raw = estimator.estimateRawTokens(vietnamese);
        int safe = estimator.estimateTokens(vietnamese);

        assertTrue(raw > 0);
        assertEquals((int) Math.ceil(raw * 1.15), safe);
    }

    @Test
    void envelopeEstimateIncludesGovernanceInstructionsAndXmlSkeletonOverhead() {
        PromptEnvelopeDto emptyEnvelope = PromptEnvelopeDto.builder().build();
        int envelopeRaw = estimator.estimateEnvelopeRawTokens(emptyEnvelope);
        int governanceOnlyRaw =
                estimator.estimateRawTokens(LocalTokenEstimator.GOVERNANCE_INSTRUCTIONS);

        assertTrue(governanceOnlyRaw >= 140);
        assertTrue(
                envelopeRaw > governanceOnlyRaw + 80,
                "Expected envelopeRaw to include governance + XML skeleton, got " + envelopeRaw);
    }

    @Test
    void sourceItemEstimateIncludesXmlTagsAttributesAndXmlEscaping() {
        ContextSourceItemDto base =
                ContextSourceItemDto.builder()
                        .sourceRef("s1")
                        .sourceType("KB_CHUNK")
                        .authority("PROJECT_KB")
                        .sourceRevision("1")
                        .sourceLinkStatus("AVAILABLE")
                        .content("Short body")
                        .build();
        int plainTextOnly =
                estimator.estimateRawTokens(base.getSourceType())
                        + estimator.estimateRawTokens(base.getAuthority())
                        + estimator.estimateRawTokens(base.getContent());
        int withXmlOverhead = estimator.estimateSourceItemRawTokens(base);
        assertTrue(withXmlOverhead > plainTextOnly + 20);

        ContextSourceItemDto longRef =
                ContextSourceItemDto.builder()
                        .sourceRef("source_ref_" + "x".repeat(80))
                        .sourceType("KB_CHUNK")
                        .authority("PROJECT_KB")
                        .sourceRevision("12345678")
                        .sourceLinkStatus("AVAILABLE")
                        .content("Short <body & \"quote\">")
                        .build();
        assertTrue(estimator.estimateSourceItemRawTokens(longRef) > withXmlOverhead);
    }

    @Test
    void richEnvelopeCountsAllSectionsAndAvoidsDoubleCountingContinuityTextBlocks() {
        PromptEnvelopeDto rich =
                PromptEnvelopeDto.builder()
                        .platformPolicy("Policy rule A & B")
                        .currentUserRequest(
                                CurrentUserRequestDto.builder()
                                        .contentBlocks(
                                                List.of(
                                                        ContentBlockDto.textBlock("Kiểm tra "),
                                                        ContentBlockDto.quoteRefBlock("q_1")))
                                        .build())
                        .intelligenceContext(
                                IntelligenceContextDto.builder()
                                        .background(
                                                IntelligenceBackgroundDto.builder()
                                                        .projectInformation("Project info")
                                                        .personalProfile("Personal profile")
                                                        .build())
                                        .instructions(
                                                IntelligenceInstructionsDto.builder()
                                                        .mandatoryRules(
                                                                List.of(
                                                                        InstructionItemDto.builder()
                                                                                .id("rule_m1")
                                                                                .priority(0)
                                                                                .content(
                                                                                        "Must obey")
                                                                                .build()))
                                                        .personalInstructions("Be concise")
                                                        .build())
                                        .build())
                        .knowledgeAndEvidence(
                                KnowledgeAndEvidenceDto.builder()
                                        .sourceOfTruth(
                                                List.of(
                                                        ContextSourceItemDto.builder()
                                                                .sourceRef("sot_1")
                                                                .sourceType("SOT_RECORD")
                                                                .authority("SOURCE_OF_TRUTH")
                                                                .sourceRevision("1")
                                                                .sourceLinkStatus("AVAILABLE")
                                                                .content("SoT decision")
                                                                .build()))
                                        .explicitReferences(
                                                List.of(
                                                        ExplicitReferenceItemDto.builder()
                                                                .id("ref_1")
                                                                .kind("QUOTE")
                                                                .sourceType("MAIN_TURN")
                                                                .authority("EXPLICIT_REFERENCE")
                                                                .sourceRevision("2")
                                                                .snapshotText("Quoted snippet")
                                                                .build()))
                                        .build())
                        .responseInstructions(
                                ResponseInstructionsDto.builder()
                                        .intentContext(
                                                IntentContextDto.builder()
                                                        .primaryIntent("ARCHITECTURE_DECISION")
                                                        .timeScope("CURRENT")
                                                        .exactLookup(true)
                                                        .resolvedEntities(List.of("CF-DEC-038"))
                                                        .build())
                                        .evidenceSufficiency(EvidenceSufficiency.SUFFICIENT)
                                        .retrievalStatus(RetrievalStatus.PARTIAL)
                                        .degradedComponents(
                                                List.of(
                                                        DegradedComponentDto.builder()
                                                                .component(
                                                                        DegradedComponentType
                                                                                .KEYWORD_SEARCH)
                                                                .status(
                                                                        DegradedComponentStatus
                                                                                .PARTIAL)
                                                                .reasonCode(
                                                                        "EXACT_LOOKUP_UNAVAILABLE")
                                                                .build()))
                                        .build())
                        .continuity(
                                List.of(
                                        ContinuityTurnDto.builder()
                                                .turnRef("turn_1")
                                                .userTextBlocks(List.of("Previous turn text"))
                                                .userContentBlocks(
                                                        List.of(
                                                                ContentBlockDto.textBlock(
                                                                        "Previous turn text"),
                                                                ContentBlockDto.quoteRefBlock(
                                                                        "hq_1")))
                                                .historicalQuotes(
                                                        List.of(
                                                                HistoricalQuoteDto.builder()
                                                                        .quoteRefId("hq_1")
                                                                        .sourceType("MAIN_TURN")
                                                                        .snapshotText(
                                                                                "Historical quote body")
                                                                        .build()))
                                                .nativeOutputSteps(
                                                        List.of(
                                                                Map.of(
                                                                        "type", "text", "text",
                                                                        "Ok")))
                                                .build()))
                        .build();

        PromptEnvelopeDto duplicateRemoved =
                PromptEnvelopeDto.builder()
                        .platformPolicy(rich.getPlatformPolicy())
                        .currentUserRequest(rich.getCurrentUserRequest())
                        .intelligenceContext(rich.getIntelligenceContext())
                        .knowledgeAndEvidence(rich.getKnowledgeAndEvidence())
                        .responseInstructions(rich.getResponseInstructions())
                        .continuity(
                                List.of(
                                        ContinuityTurnDto.builder()
                                                .turnRef("turn_1")
                                                .userTextBlocks(List.of())
                                                .userContentBlocks(
                                                        rich.getContinuity()
                                                                .getFirst()
                                                                .getUserContentBlocks())
                                                .historicalQuotes(
                                                        rich.getContinuity()
                                                                .getFirst()
                                                                .getHistoricalQuotes())
                                                .nativeOutputSteps(
                                                        rich.getContinuity()
                                                                .getFirst()
                                                                .getNativeOutputSteps())
                                                .build()))
                        .build();

        assertEquals(
                estimator.estimateEnvelopeRawTokens(duplicateRemoved),
                estimator.estimateEnvelopeRawTokens(rich));
        assertEquals(659, estimator.estimateEnvelopeRawTokens(rich));
    }
}
