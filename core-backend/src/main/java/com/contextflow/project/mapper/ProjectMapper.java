package com.contextflow.project.mapper;

import com.contextflow.project.dto.ProjectCreateRequest;
import com.contextflow.project.dto.ProjectPatchRequest;
import com.contextflow.project.dto.ProjectResponse;
import com.contextflow.project.entity.Project;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface ProjectMapper {
    ProjectResponse toResponse(Project project);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "description", source = "description")
    Project toEntity(ProjectCreateRequest request);

    @BeanMapping(
            ignoreByDefault = true,
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "description", source = "description")
    void update(ProjectPatchRequest request, @MappingTarget Project project);
}
