package com.contextflow.identity.mapper;

import com.contextflow.identity.dto.SkillResponse;
import com.contextflow.identity.entity.PersonalSkill;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PersonalSkillMapper {

    @Mapping(target = "enabled", source = "enabled")
    SkillResponse toResponse(PersonalSkill skill);
}
