package com.contextflow.sot.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.ai.service.TaskModelConfig;
import com.contextflow.conversation.dto.ConversationStatus;
import com.contextflow.conversation.dto.MainStageStatus;
import com.contextflow.conversation.entity.MainStage;
import com.contextflow.conversation.entity.SubBranch;
import com.contextflow.conversation.repository.MainStageRepository;
import com.contextflow.conversation.repository.SubBranchRepository;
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
    private MainStageRepository mainStageRepository;
    private SubBranchRepository subBranchRepository;
    private SotAutoDistillationService service;

    @BeforeEach
    void setUp() {
        sotDecisionRepository = mock(SotDecisionRepository.class);
        sotDecisionService = mock(SotDecisionService.class);
        credentialDispatchService = mock(CredentialDispatchService.class);
        continuityEpochService = mock(ContinuityEpochService.class);
        generateAiClient = mock(GenerateAiClient.class);
        knowledgeIngestionService = mock(KnowledgeIngestionService.class);
        mainStageRepository = mock(MainStageRepository.class);
        subBranchRepository = mock(SubBranchRepository.class);
        service =
                new SotAutoDistillationService(
                        sotDecisionRepository,
                        sotDecisionService,
                        credentialDispatchService,
                        continuityEpochService,
                        generateAiClient,
                        knowledgeIngestionService,
                        mainStageRepository,
                        subBranchRepository,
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

    @Test
    void autoRenamesDefaultMainStageAndPreservesCustomMainStageTitle() {
        UUID projectId = UUID.randomUUID();
        UUID defaultStageId = UUID.randomUUID();
        UUID customStageId = UUID.randomUUID();
        UUID turnId = UUID.randomUUID();

        MainStage defaultStage =
                MainStage.builder()
                        .id(defaultStageId)
                        .projectId(projectId)
                        .conversationId(UUID.randomUUID())
                        .stageOrder(1)
                        .title("Main 1")
                        .status(MainStageStatus.ACTIVE)
                        .createdAt(java.time.Instant.now())
                        .build();
        MainStage customStage =
                MainStage.builder()
                        .id(customStageId)
                        .projectId(projectId)
                        .conversationId(UUID.randomUUID())
                        .stageOrder(2)
                        .title("Giai đoạn thanh toán")
                        .status(MainStageStatus.ACTIVE)
                        .createdAt(java.time.Instant.now())
                        .build();
        when(mainStageRepository.findByIdAndProjectId(defaultStageId, projectId))
                .thenReturn(Optional.of(defaultStage));
        when(mainStageRepository.findByIdAndProjectId(customStageId, projectId))
                .thenReturn(Optional.of(customStage));
        when(sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE"))
                .thenReturn(List.of());

        ObjectNode parsed = JSON.createObjectNode();
        parsed.put("has_decision", false);
        parsed.put("action", "NONE");
        parsed.put("kb_title", "");
        parsed.put("kb_summary", "");
        parsed.put("suggested_title", "Thiết kế Database PostgreSQL");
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
                projectId,
                defaultStageId,
                turnId,
                1L,
                1L,
                "Bắt đầu thiết kế database PostgreSQL nhé",
                "Được rồi, mình sẽ thiết kế schema PostgreSQL.");
        assertEquals("Thiết kế Database PostgreSQL", defaultStage.getTitle());
        verify(mainStageRepository).save(defaultStage);

        service.distillMainTurnNow(
                projectId,
                customStageId,
                turnId,
                1L,
                1L,
                "Bắt đầu thiết kế database PostgreSQL nhé",
                "Được rồi.");
        assertEquals("Giai đoạn thanh toán", customStage.getTitle());
        verify(mainStageRepository, never()).save(customStage);
    }

    @Test
    void autoTitlesDefaultSubBranchWithoutTouchingSotOrKbAndSkipsCustomBranch() {
        UUID projectId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        UUID defaultBranchId = UUID.randomUUID();
        UUID customBranchId = UUID.randomUUID();

        SubBranch defaultBranch =
                SubBranch.builder()
                        .id(defaultBranchId)
                        .projectId(projectId)
                        .conversationId(conversationId)
                        .mainStageId(UUID.randomUUID())
                        .anchorTurnId(UUID.randomUUID())
                        .title("Nhánh phụ mới")
                        .status(ConversationStatus.ACTIVE)
                        .createdAt(java.time.Instant.now())
                        .build();
        SubBranch customBranch =
                SubBranch.builder()
                        .id(customBranchId)
                        .projectId(projectId)
                        .conversationId(conversationId)
                        .mainStageId(UUID.randomUUID())
                        .anchorTurnId(UUID.randomUUID())
                        .title("So sánh Redis vs Memcached")
                        .status(ConversationStatus.ACTIVE)
                        .createdAt(java.time.Instant.now())
                        .build();

        when(subBranchRepository.findByProjectIdAndConversationIdAndId(
                        projectId, conversationId, defaultBranchId))
                .thenReturn(Optional.of(defaultBranch));
        when(subBranchRepository.findByProjectIdAndConversationIdAndId(
                        projectId, conversationId, customBranchId))
                .thenReturn(Optional.of(customBranch));

        ObjectNode parsed = JSON.createObjectNode();
        parsed.put("suggested_title", "Thử nghiệm MongoDB cho log");
        ObjectNode wire = JSON.createObjectNode();
        wire.set("parsed_json", parsed);
        when(generateAiClient.generateTitleSuggestion(
                        any(), any(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(wire);

        service.autoTitleSubBranchNow(
                projectId,
                conversationId,
                defaultBranchId,
                1L,
                "Thử dùng MongoDB để lưu log xem sao",
                "MongoDB rất hợp để lưu log phi cấu trúc.");

        assertEquals("Thử nghiệm MongoDB cho log", defaultBranch.getTitle());
        verify(subBranchRepository).save(defaultBranch);
        verifyNoInteractions(sotDecisionService, knowledgeIngestionService);

        service.autoTitleSubBranchNow(
                projectId,
                conversationId,
                customBranchId,
                1L,
                "So sánh hiệu năng đọc ghi",
                "Redis hỗ trợ cấu trúc dữ liệu phong phú hơn.");
        assertEquals("So sánh Redis vs Memcached", customBranch.getTitle());
        verify(generateAiClient, times(1))
                .generateTitleSuggestion(
                        any(), any(), anyString(), anyString(), anyString(), anyString());
        verify(subBranchRepository, never()).save(customBranch);
    }

    @Test
    void supersedesExistingSotDecisionWhenConfirmedKnowledgeNoteUpdatesDecision() {
        UUID projectId = UUID.randomUUID();
        UUID existingSotId = UUID.randomUUID();
        UUID kbItemId = UUID.randomUUID();

        SotDecision existing = new SotDecision();
        existing.setId(existingSotId);
        existing.setTitle("Ngôn ngữ dự án: Tiếng Trung");
        existing.setScopeDescription("Toàn dự án");
        existing.setDecisionContent("Dự án chuyển sang học tiếng Trung.");
        existing.setSourceRevision(1L);
        when(sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE"))
                .thenReturn(List.of(existing));

        ObjectNode parsed = JSON.createObjectNode();
        parsed.put("has_decision", true);
        parsed.put("action", "SUPERSEDE");
        parsed.put("target_decision_ref", "sot_1");
        parsed.put("title", "Ngôn ngữ dự án: Tiếng Anh");
        parsed.put("scope_description", "Toàn dự án");
        parsed.put("decision_content", "Dự án chuyển sang học tiếng Anh.");
        parsed.put("rationale", "Người dùng chốt lại mục tiêu học tiếng Anh từ nhánh phụ.");
        parsed.put("kb_title", "");
        parsed.put("kb_summary", "");
        parsed.put("suggested_title", "");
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

        service.distillConfirmedKnowledgeNow(
                projectId,
                kbItemId,
                "Condensed Context Note",
                "Người dùng chốt chuyển dự án sang học tiếng Anh.");

        ArgumentCaptor<SotDecisionCreateRequest> captor =
                ArgumentCaptor.forClass(SotDecisionCreateRequest.class);
        verify(sotDecisionService)
                .supersede(
                        eq(projectId),
                        eq(existingSotId),
                        eq("auto-sot-kb-" + kbItemId),
                        captor.capture());
        SotDecisionCreateRequest req = captor.getValue();
        assertEquals("Ngôn ngữ dự án: Tiếng Anh", req.getTitle());
        assertEquals("KB_ITEM", req.getEvidences().getFirst().getEvidenceKind());
        assertEquals(kbItemId, req.getEvidences().getFirst().getEvidenceSourceId());
        verifyNoInteractions(knowledgeIngestionService);
    }
}
