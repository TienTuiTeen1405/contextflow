package com.contextflow.project.mapper;

import com.contextflow.project.dto.ProjectIntelligenceResponse;
import com.contextflow.project.dto.ProjectIntelligenceUpdateRequest;
import com.contextflow.project.dto.ProjectRuleCreateRequest;
import com.contextflow.project.dto.ProjectRulePatchRequest;
import com.contextflow.project.dto.ProjectRuleResponse;
import com.contextflow.project.dto.ProjectSkillCreateRequest;
import com.contextflow.project.dto.ProjectSkillPatchRequest;
import com.contextflow.project.dto.ProjectSkillResponse;
import com.contextflow.project.entity.Project;
import com.contextflow.project.entity.ProjectRule;
import com.contextflow.project.entity.ProjectSkill;
import java.util.List;
import java.util.UUID;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ProjectIntelligenceMapper {
    ProjectIntelligenceResponse toResponse(
            Project project, List<ProjectRule> rules, List<ProjectSkill> skills);

    @BeanMapping(
            ignoreByDefault = true,
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "projectInformation", source = "projectInformation")
    @Mapping(target = "projectIntelligenceEnabled", source = "projectIntelligenceEnabled")
    void update(ProjectIntelligenceUpdateRequest request, @MappingTarget Project project);

    ProjectRuleResponse toResponse(ProjectRule rule);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "projectId", source = "projectId")
    @Mapping(target = "name", source = "request.name")
    @Mapping(target = "content", source = "request.content")
    @Mapping(target = "enforcementLevel", source = "request.enforcementLevel")
    @Mapping(target = "enabled", source = "request.enabled")
    @Mapping(target = "priority", source = "request.priority")
    ProjectRule create(UUID projectId, ProjectRuleCreateRequest request);

    @BeanMapping(
            ignoreByDefault = true,
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "content", source = "content")
    @Mapping(target = "enforcementLevel", source = "enforcementLevel")
    @Mapping(target = "enabled", source = "enabled")
    @Mapping(target = "priority", source = "priority")
    void update(ProjectRulePatchRequest request, @MappingTarget ProjectRule rule);

    ProjectSkillResponse toResponse(ProjectSkill skill);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "projectId", source = "projectId")
    @Mapping(target = "name", source = "request.name")
    @Mapping(target = "content", source = "request.content")
    @Mapping(target = "description", source = "request.description")
    @Mapping(target = "enabled", source = "request.enabled")
    @Mapping(target = "priority", source = "request.priority")
    ProjectSkill create(UUID projectId, ProjectSkillCreateRequest request);

    @BeanMapping(
            ignoreByDefault = true,
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "content", source = "content")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "enabled", source = "enabled")
    @Mapping(target = "priority", source = "priority")
    void update(ProjectSkillPatchRequest request, @MappingTarget ProjectSkill skill);
}
