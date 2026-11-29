package com.contextflow.identity.mapper;

import com.contextflow.identity.dto.ProfilePatchRequest;
import com.contextflow.identity.dto.UserProfileResponse;
import com.contextflow.identity.entity.UserEntity;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserProfileMapper {

    @Mapping(target = "hasLocalPassword", expression = "java(user.getPasswordHash() != null)")
    UserProfileResponse toResponse(UserEntity user);

    @BeanMapping(
            ignoreByDefault = true,
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "displayName", source = "displayName")
    @Mapping(target = "themePreference", source = "themePreference")
    void updateFromPatch(ProfilePatchRequest request, @MappingTarget UserEntity user);
}
