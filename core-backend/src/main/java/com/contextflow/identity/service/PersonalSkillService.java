package com.contextflow.identity.service;

import com.contextflow.identity.dto.PersonalIntelligenceResponse;
import com.contextflow.identity.dto.PersonalIntelligenceUpdateRequest;
import com.contextflow.identity.dto.SkillCreateRequest;
import com.contextflow.identity.dto.SkillPatchRequest;
import com.contextflow.identity.dto.SkillResponse;
import java.util.UUID;

public interface PersonalSkillService {

    PersonalIntelligenceResponse getPersonalIntelligence();

    PersonalIntelligenceResponse updatePersonalIntelligence(
            PersonalIntelligenceUpdateRequest request);

    SkillResponse createSkill(SkillCreateRequest request);

    SkillResponse updateSkill(UUID skillId, SkillPatchRequest request);

    void deleteSkill(UUID skillId);
}
