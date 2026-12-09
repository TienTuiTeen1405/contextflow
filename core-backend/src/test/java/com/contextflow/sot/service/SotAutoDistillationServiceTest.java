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
    private SotAutoDistillationService service;

    @BeforeEach
    void setUp() {
        sotDecisionRepository = mock(SotDecisionRepository.class);
        sotDecisionService = mock(SotDecisionService.class);
        credentialDispatchService = mock(CredentialDispatchService.class);
        continuityEpochService = mock(ContinuityEpochService.class);
        generateAiClient = mock(GenerateAiClient.class);
        service =
                new SotAutoDistillationService(
                        sotDecisionRepository,
                        sotDecisionService,
                        credentialDispatchService,
                        continuityEpochService,
                        generateAiClient,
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
    void createsCleanSotDecisionWhenSystemAiDetectsDecision() {
        UUID projectId = UUID.randomUUID();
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
                projectId, turnId, 4L, "Chốt dùng MySQL", "Đã ghi nhận dùng MySQL.");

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
                projectId, turnId, 5L, "Đổi sang MongoDB nhé", "Đã ghi nhận MongoDB.");

        verify(sotDecisionService)
                .supersede(eq(projectId), eq(oldDecisionId), eq("auto-sot-" + turnId), any());
        verify(sotDecisionService, never()).create(any(), any(), any());
    }

    @Test
    void skipsWhenNoDecisionOrNoPlatformKey() {
        UUID projectId = UUID.randomUUID();
        UUID turnId = UUID.randomUUID();
        when(sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE"))
                .thenReturn(List.of());

        ObjectNode parsed = JSON.createObjectNode();
        parsed.put("has_decision", false);
        parsed.put("action", "NONE");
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
                projectId, turnId, 6L, "Dự án đang dùng database nào?", "Hiện đang dùng MySQL.");
        verifyNoInteractions(sotDecisionService);

        when(credentialDispatchService.resolveActivePlatformCredentialForDispatch())
                .thenReturn(Optional.empty());
        service.distillMainTurnNow(projectId, turnId, 7L, "Chốt dùng Redis", "OK");
        verifyNoInteractions(sotDecisionService);
    }
}
