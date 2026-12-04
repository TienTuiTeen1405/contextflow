package com.contextflow.export.mapper;

import com.contextflow.export.dto.KnowledgeItemExport;
import com.contextflow.export.dto.ProjectExport;
import com.contextflow.export.dto.RuleExport;
import com.contextflow.export.dto.SkillExport;
import com.contextflow.export.dto.SotDecisionExport;
import com.contextflow.export.dto.SotEvidenceExport;
import com.contextflow.export.dto.TombstoneExport;
import com.contextflow.identity.dto.SkillResponse;
import com.contextflow.knowledge.dto.KnowledgeItemResponse;
import com.contextflow.project.dto.ProjectRuleResponse;
import com.contextflow.project.dto.ProjectSkillResponse;
import com.contextflow.project.entity.Project;
import com.contextflow.sot.dto.SotDecisionEvidenceResponse;
import com.contextflow.sot.dto.SotDecisionResponse;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/** Copies only the allowed fields of other domains' read models into export documents. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ExportDocumentMapper {
    ProjectExport toExport(Project project);

    @Mapping(target = "status", constant = "ACTIVE")
    @Mapping(target = "sourceTombstone", source = "tombstone")
    KnowledgeItemExport toExport(KnowledgeItemResponse item, TombstoneExport tombstone);

    @Mapping(target = "supersededByDecisionId", source = "successorId")
    SotDecisionExport toExport(SotDecisionResponse decision, UUID successorId);

    SotEvidenceExport toExport(SotDecisionEvidenceResponse evidence);

    RuleExport toExport(ProjectRuleResponse rule);

    SkillExport toExport(ProjectSkillResponse skill);

    SkillExport toExport(SkillResponse skill);
}
