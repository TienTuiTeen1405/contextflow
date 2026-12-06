package com.contextflow.export.service;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.export.dto.ConversationDocument;
import com.contextflow.export.dto.ConversationExport;
import com.contextflow.export.dto.ExportDocument;
import com.contextflow.export.dto.ExportScope;
import com.contextflow.export.dto.KnowledgeItemExport;
import com.contextflow.export.dto.PersonalIntelligenceDocument;
import com.contextflow.export.dto.ProjectArchiveDocument;
import com.contextflow.export.dto.ProjectConfigurationDocument;
import com.contextflow.export.dto.SotDecisionExport;
import com.contextflow.export.dto.TombstoneExport;
import com.contextflow.export.mapper.ExportDocumentMapper;
import com.contextflow.export.repository.ExportReadRepository;
import com.contextflow.identity.dto.PersonalIntelligenceResponse;
import com.contextflow.identity.service.PersonalSkillService;
import com.contextflow.knowledge.service.KnowledgeItemService;
import com.contextflow.project.dto.ProjectIntelligenceResponse;
import com.contextflow.project.entity.Project;
import com.contextflow.project.service.ProjectIntelligenceService;
import com.contextflow.project.service.ProjectService;
import com.contextflow.sot.dto.SotDecisionResponse;
import com.contextflow.sot.service.SotDecisionService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads everything one export needs from a single database snapshot. Access and soft-delete rules
 * come from the owning domain services, which act for the current user.
 */
@Component
@RequiredArgsConstructor
public class ExportDocumentAssembler {
    private static final String REVOKED = "REVOKED";

    private final ProjectService projects;
    private final ProjectIntelligenceService projectIntelligence;
    private final PersonalSkillService personalIntelligence;
    private final KnowledgeItemService knowledgeItems;
    private final SotDecisionService sotDecisions;
    private final ExportReadRepository readRepository;
    private final ExportDocumentMapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ExportDocument assemble(ExportScope scope, UUID projectId, UUID conversationId) {
        return switch (scope) {
            case PROJECT_ARCHIVE -> projectArchive(projectId);
            case CONVERSATION -> conversation(projectId, conversationId);
            case PERSONAL_INTELLIGENCE -> personalIntelligence();
            case PROJECT_CONFIGURATION -> projectConfiguration(projectId);
        };
    }

    private ProjectArchiveDocument projectArchive(UUID projectId) {
        Project project = projects.requireAccessible(projectId);
        Map<UUID, TombstoneExport> tombstones = readRepository.findTombstones(projectId);
        List<KnowledgeItemExport> knowledgeBase =
                knowledgeItems.list(projectId, null, null).items().stream()
                        .map(item ->
                                mapper.toExport(item, tombstones.get(item.sourceTombstoneId())))
                        .toList();
        return ProjectArchiveDocument.builder()
                .exportVersion(ExportDocument.VERSION)
                .exportedAt(clock.instant())
                .project(mapper.toExport(project))
                .knowledgeBase(knowledgeBase)
                .sourceOfTruth(sourceOfTruth(projectId))
                .build();
    }

    private List<SotDecisionExport> sourceOfTruth(UUID projectId) {
        List<SotDecisionResponse> decisions =
                sotDecisions.list(projectId, true).items().stream()
                        .filter(decision -> !REVOKED.equals(decision.status()))
                        .toList();
        Map<UUID, UUID> successors =
                decisions.stream()
                        .filter(decision -> decision.supersedesDecisionId() != null)
                        .collect(
                                Collectors.toMap(
                                        SotDecisionResponse::supersedesDecisionId,
                                        SotDecisionResponse::id));
        return decisions.stream()
                .map(decision -> mapper.toExport(decision, successors.get(decision.id())))
                .toList();
    }

    private ConversationDocument conversation(UUID projectId, UUID conversationId) {
        Project project = projects.requireAccessible(projectId);
        ConversationExport conversation =
                readRepository
                        .findConversation(projectId, conversationId)
                        .orElseThrow(ApiProblem::missing);
        return ConversationDocument.builder()
                .exportVersion(ExportDocument.VERSION)
                .exportedAt(clock.instant())
                .project(mapper.toExport(project))
                .conversation(conversation)
                .stages(
                        readRepository.findStages(
                                projectId,
                                conversationId,
                                readRepository.findTombstones(projectId)))
                .build();
    }

    private PersonalIntelligenceDocument personalIntelligence() {
        PersonalIntelligenceResponse personal = personalIntelligence.getPersonalIntelligence();
        return PersonalIntelligenceDocument.builder()
                .exportVersion(ExportDocument.VERSION)
                .exportedAt(clock.instant())
                .personalIntelligenceEnabled(personal.isPersonalIntelligenceEnabled())
                .personalProfileText(personal.getPersonalProfileText())
                .personalInstructions(personal.getPersonalInstructions())
                .personalSkills(
                        personal.getPersonalSkills().stream().map(mapper::toExport).toList())
                .build();
    }

    private ProjectConfigurationDocument projectConfiguration(UUID projectId) {
        Project project = projects.requireAccessible(projectId);
        ProjectIntelligenceResponse configuration = projectIntelligence.get(projectId);
        return ProjectConfigurationDocument.builder()
                .exportVersion(ExportDocument.VERSION)
                .exportedAt(clock.instant())
                .project(mapper.toExport(project))
                .projectIntelligenceEnabled(configuration.isProjectIntelligenceEnabled())
                .projectInformation(configuration.getProjectInformation())
                .rules(configuration.getRules().stream().map(mapper::toExport).toList())
                .skills(configuration.getSkills().stream().map(mapper::toExport).toList())
                .build();
    }
}
