package com.contextflow.sot.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.ai.service.TaskModelConfig;
import com.contextflow.credential.dto.DeclaredTier;
import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import com.contextflow.sot.dto.SotDecisionCreateRequest;
import com.contextflow.sot.entity.SotDecision;
import com.contextflow.sot.repository.SotDecisionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SotAutoDistillationServiceTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private SotDecisionRepository sotDecisionRepository;
    private SotDecisionService sotDecisionService;
    private CredentialDispatchService credentialDispatchService;
    private ContinuityEpochService continuityEpochService;
    private GenerateAiClient generateAiClient;
    private KnowledgeIngestionService knowledgeIngestionService;
    private SotAutoDistillationService service;

    @BeforeEach
    void setUp() {
        sotDecisionRepository = mock(SotDecisionRepository.class);
        sotDecisionService = mock(SotDecisionService.class);
        credentialDispatchService = mock(CredentialDispatchService.class);
        continuityEpochService = mock(ContinuityEpochService.class);
        generateAiClient = mock(GenerateAiClient.class);
        knowledgeIngestionService = mock(KnowledgeIngestionService.class);
        service =
                new SotAutoDistillationService(
                        sotDecisionRepository,
                        sotDecisionService,
                        credentialDispatchService,
                        continuityEpochService,
                        generateAiClient,
                        knowledgeIngestionService,
                        true);

        when(credentialDispatchService.resolveActivePlatformCredentialForDispatch())
                .thenReturn(
                        Optional.of(
                                DecryptedCredentialSnapshot.builder()
                                        .credentialId(UUID.randomUUID())
                                        .credentialVersion(1L)
                                        .declaredTier(DeclaredTier.FREE)
                                        .apiKey("platform-key")
                                        .build()));
        TaskModelConfig config = new TaskModelConfig();
        config.setPrimaryModel("gemini-3.8-flash");
        config.setApiInterface("INTERACTIONS");
        when(continuityEpochService.resolveChatModelConfig("MAIN_STAGE_CONDENSATION"))
                .thenReturn(config);
    }

    @Test
    void createsCleanSotDecisionAndDistillsKbWhenSystemAiDetectsDecision() {
        UUID projectId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        UUID turnId = UUID.randomUUID();
        when(sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE"))
                .thenReturn(List.of());

        ObjectNode parsed = JSON.createObjectNode();
        parsed.put("has_decision", true);
        parsed.put("action", "CREATE");
        parsed.put("target_decision_ref", "");
        parsed.put("title", "Cơ sở dữ liệu chính: MySQL");
        parsed.put("scope_description", "Backend / Database");
        parsed.put("decision_content", "Dự án sử dụng MySQL làm cơ sở dữ liệu chính.");
        parsed.put("rationale", "Phù hợp hạ tầng hiện tại.");
        parsed.put("kb_title", "Cơ sở dữ liệu chính: MySQL");
        parsed.put("kb_summary", "Dự án sử dụng MySQL làm cơ sở dữ liệu chính.");
        ObjectNode wire = JSON.createObjectNode();
        wire.set("parsed_json", parsed);

        when(generateAiClient.generateSotDistillation(
                        any(),
                        any(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyList()))
                .thenReturn(wire);

        service.distillMainTurnNow(
                projectId, stageId, turnId, 4L, 1L, "Chốt dùng MySQL", "Đã ghi nhận dùng MySQL.");

        verify(knowledgeIngestionService)
                .reingestDistilledMainTurn(
                        projectId,
                        stageId,
                        turnId,
                        1L,
                        "Cơ sở dữ liệu chính: MySQL",
                        "Dự án sử dụng MySQL làm cơ sở dữ liệu chính.");

        ArgumentCaptor<SotDecisionCreateRequest> captor =
                ArgumentCaptor.forClass(SotDecisionCreateRequest.class);
        verify(sotDecisionService)
                .create(eq(projectId), eq("auto-sot-" + turnId), captor.capture());
        SotDecisionCreateRequest req = captor.getValue();
        assertTrue(req.getUserConfirmed());
        assertEquals("Cơ sở dữ liệu chính: MySQL", req.getTitle());
        assertEquals("Backend / Database", req.getScopeDescription());
        assertEquals("MAIN_TURN", req.getEvidences().getFirst().getEvidenceKind());
        assertEquals(turnId, req.getEvidences().getFirst().getEvidenceSourceId());
    }

    @Test
    void supersedesExistingSotWhenSystemAiDetectsRevision() {
        UUID projectId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        UUID turnId = UUID.randomUUID();
        UUID oldDecisionId = UUID.randomUUID();
        SotDecision existing = new SotDecision();
        existing.setId(oldDecisionId);
        existing.setTitle("Cơ sở dữ liệu chính: MySQL");
        existing.setScopeDescription("Backend / Database");
        existing.setDecisionContent("Dùng MySQL");
        existing.setSourceRevision(1L);

        when(sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE"))
                .thenReturn(List.of(existing));

        ObjectNode parsed = JSON.createObjectNode();
        parsed.put("has_decision", true);
        parsed.put("action", "SUPERSEDE");
        parsed.put("target_decision_ref", "sot_1");
        parsed.put("title", "Cơ sở dữ liệu chính: MongoDB");
        parsed.put("scope_description", "Backend / Database");
        parsed.put("decision_content", "Dự án chuyển sang dùng MongoDB làm cơ sở dữ liệu chính.");
        parsed.put("rationale", "Phù hợp dữ liệu phi cấu trúc.");
        ObjectNode wire = JSON.createObjectNode();
        wire.set("parsed_json", parsed);

        when(generateAiClient.generateSotDistillation(
                        any(),
                        any(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyList()))
                .thenReturn(wire);

        service.distillMainTurnNow(
                projectId, stageId, turnId, 5L, 1L, "Đổi sang MongoDB nhé", "Đã ghi nhận MongoDB.");

        verify(sotDecisionService)
                .supersede(eq(projectId), eq(oldDecisionId), eq("auto-sot-" + turnId), any());
        verify(sotDecisionService, never()).create(any(), any(), any());
    }

    @Test
    void distillsKbEvenWithoutSotDecisionAndSkipsWhenBlankOrNoPlatformKey() {
        UUID projectId = UUID.randomUUID();
        UUID stageId = UUID.randomUUID();
        UUID turnId = UUID.randomUUID();
        when(sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE"))
                .thenReturn(List.of());

        ObjectNode kbOnlyParsed = JSON.createObjectNode();
        kbOnlyParsed.put("has_decision", false);
        kbOnlyParsed.put("action", "NONE");
        kbOnlyParsed.put("kb_title", "Tóm tắt cấu trúc bảng users");
        kbOnlyParsed.put("kb_summary", "Bảng users gồm id, email và password_hash.");
        ObjectNode kbOnlyWire = JSON.createObjectNode();
        kbOnlyWire.set("parsed_json", kbOnlyParsed);

        when(generateAiClient.generateSotDistillation(
                        any(),
                        any(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyList()))
                .thenReturn(kbOnlyWire);

        service.distillMainTurnNow(
                projectId,
                stageId,
                turnId,
                6L,
                1L,
                "Bảng users cần những cột nào?",
                "Bảng users nên có id, email, password_hash.");
        verifyNoInteractions(sotDecisionService);
        verify(knowledgeIngestionService)
                .reingestDistilledMainTurn(
                        projectId,
                        stageId,
                        turnId,
                        1L,
                        "Tóm tắt cấu trúc bảng users",
                        "Bảng users gồm id, email và password_hash.");

        ObjectNode emptyParsed = JSON.createObjectNode();
        emptyParsed.put("has_decision", false);
        emptyParsed.put("action", "NONE");
        emptyParsed.put("kb_title", "");
        emptyParsed.put("kb_summary", "");
        ObjectNode emptyWire = JSON.createObjectNode();
        emptyWire.set("parsed_json", emptyParsed);
        when(generateAiClient.generateSotDistillation(
                        any(),
                        any(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyList()))
                .thenReturn(emptyWire);

        service.distillMainTurnNow(projectId, stageId, turnId, 7L, 1L, "Xin chào", "Chào bạn!");
        verifyNoMoreInteractions(knowledgeIngestionService);

        when(credentialDispatchService.resolveActivePlatformCredentialForDispatch())
                .thenReturn(Optional.empty());
        service.distillMainTurnNow(projectId, stageId, turnId, 8L, 1L, "Chốt dùng Redis", "OK");
        verifyNoInteractions(sotDecisionService);
    }
}
