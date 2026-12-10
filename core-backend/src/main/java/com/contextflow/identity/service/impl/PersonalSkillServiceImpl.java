package com.contextflow.identity.service.impl;

import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import com.contextflow.admin.template.repository.IntelligenceTemplateRepository;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.identity.dto.PersonalIntelligenceResponse;
import com.contextflow.identity.dto.PersonalIntelligenceUpdateRequest;
import com.contextflow.identity.dto.SkillCreateRequest;
import com.contextflow.identity.dto.SkillPatchRequest;
import com.contextflow.identity.dto.SkillResponse;
import com.contextflow.identity.entity.PersonalSkill;
import com.contextflow.identity.entity.UserEntity;
import com.contextflow.identity.mapper.PersonalSkillMapper;
import com.contextflow.identity.repository.PersonalSkillRepository;
import com.contextflow.identity.repository.UserRepository;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.identity.service.PersonalSkillService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PersonalSkillServiceImpl implements PersonalSkillService {

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final PersonalSkillRepository personalSkillRepository;
    private final PersonalSkillMapper personalSkillMapper;
    private final IntelligenceTemplateRepository intelligenceTemplateRepository;

    @Override
    @Transactional(readOnly = true)
    public PersonalIntelligenceResponse getPersonalIntelligence() {
        UUID userId = currentUserProvider.getCurrentUserId();

        UserEntity user = userRepository.findById(userId).orElseThrow(ApiProblem::missing);

        PersonalIntelligenceResponse response = new PersonalIntelligenceResponse();

        response.setPersonalIntelligenceEnabled(user.isPersonalIntelligenceEnabled());
        response.setPersonalProfileText(user.getPersonalProfileText());
        response.setPersonalInstructions(user.getPersonalInstructions());

        List<SkillResponse> skills =
                personalSkillRepository.findAllByUserIdOrderByPriorityAscIdAsc(userId).stream()
                        .map(personalSkillMapper::toResponse)
                        .toList();

        response.setPersonalSkills(skills);

        return response;
    }

    @Override
    public PersonalIntelligenceResponse updatePersonalIntelligence(
            PersonalIntelligenceUpdateRequest request) {

        if (request == null || request.getPersonalIntelligenceEnabled() == null) {
            throw ApiProblem.invalid("personalIntelligenceEnabled is required.");
        }

        UUID userId = currentUserProvider.getCurrentUserId();

        UserEntity user = userRepository.findById(userId).orElseThrow(ApiProblem::missing);

        user.setPersonalIntelligenceEnabled(request.getPersonalIntelligenceEnabled());
        if (request.hasPersonalProfileText()) {
            user.setPersonalProfileText(request.getPersonalProfileText());
        }
        if (request.hasPersonalInstructions()) {
            user.setPersonalInstructions(request.getPersonalInstructions());
        }
        user.setUpdatedAt(Instant.now());

        userRepository.save(user);

        return getPersonalIntelligence();
    }

    @Override
    public SkillResponse createSkill(SkillCreateRequest request) {
        if (request == null) {
            throw ApiProblem.invalid("Request body is required.");
        }

        String resolvedName;
        String resolvedDescription;
        String resolvedContent;

        if (request.getSourceTemplateId() != null) {
            IntelligenceTemplateResponse template =
                    intelligenceTemplateRepository
                            .findById(request.getSourceTemplateId())
                            .orElseThrow(() ->
                                    ApiProblem.invalid(
                                            "Referenced intelligence template does not"
                                                    + " exist."));
            if (template.getTemplateType() != IntelligenceTemplateType.PROJECT_SKILL) {
                throw ApiProblem.invalid(
                        "sourceTemplateId must reference a PROJECT_SKILL template.");
            }
            if (request.getName() != null) {
                if (request.getName().isBlank()) {
                    throw ApiProblem.invalid("Skill name is required.");
                }
                resolvedName = request.getName().trim();
            } else {
                resolvedName = template.getName();
            }
            if (request.getContent() != null) {
                if (request.getContent().isBlank()) {
                    throw ApiProblem.invalid("Skill content is required.");
                }
                resolvedContent = request.getContent();
            } else {
                resolvedContent = template.getContent();
            }
            resolvedDescription =
                    request.hasDescription() ? request.getDescription() : template.getDescription();
        } else {
            if (request.getName() == null || request.getName().isBlank()) {
                throw ApiProblem.invalid("Skill name is required.");
            }
            if (request.getContent() == null || request.getContent().isBlank()) {
                throw ApiProblem.invalid("Skill content is required.");
            }
            resolvedName = request.getName().trim();
            resolvedDescription = request.getDescription();
            resolvedContent = request.getContent();
        }

        int priority = request.getPriority() == null ? 100 : request.getPriority();

        if (priority < 0) {
            throw ApiProblem.invalid("Priority must be greater than or equal to 0.");
        }

        UUID userId = currentUserProvider.getCurrentUserId();
        Instant now = Instant.now();

        PersonalSkill skill = new PersonalSkill();
        skill.setId(UUID.randomUUID());
        skill.setUserId(userId);
        skill.setName(resolvedName);
        skill.setDescription(resolvedDescription);
        skill.setContent(resolvedContent);
        skill.setPriority(priority);
        skill.setEnabled(request.getEnabled() == null || request.getEnabled());
        skill.setCreatedAt(now);
        skill.setUpdatedAt(now);

        PersonalSkill savedSkill = personalSkillRepository.save(skill);

        return personalSkillMapper.toResponse(savedSkill);
    }

    @Override
    public SkillResponse updateSkill(UUID skillId, SkillPatchRequest request) {

        if (request == null || !request.isUpdatePresent()) {
            throw ApiProblem.invalid("At least one skill field is required.");
        }

        UUID userId = currentUserProvider.getCurrentUserId();

        PersonalSkill skill =
                personalSkillRepository
                        .findByIdAndUserId(skillId, userId)
                        .orElseThrow(ApiProblem::missing);

        if (request.getName() != null) {
            if (request.getName().isBlank()) {
                throw ApiProblem.invalid("Skill name is required.");
            }
            skill.setName(request.getName().trim());
        }

        if (request.hasDescription()) {
            skill.setDescription(request.getDescription());
        }

        if (request.getContent() != null) {
            if (request.getContent().isBlank()) {
                throw ApiProblem.invalid("Skill content is required.");
            }
            skill.setContent(request.getContent());
        }

        if (request.getPriority() != null) {
            if (request.getPriority() < 0) {
                throw ApiProblem.invalid("Priority must be greater than or equal to 0.");
            }
            skill.setPriority(request.getPriority());
        }

        if (request.getEnabled() != null) {
            skill.setEnabled(request.getEnabled());
        }

        skill.setUpdatedAt(Instant.now());

        PersonalSkill savedSkill = personalSkillRepository.save(skill);

        return personalSkillMapper.toResponse(savedSkill);
    }

    @Override
    public void deleteSkill(UUID skillId) {
        UUID userId = currentUserProvider.getCurrentUserId();

        PersonalSkill skill =
                personalSkillRepository
                        .findByIdAndUserId(skillId, userId)
                        .orElseThrow(ApiProblem::missing);

        personalSkillRepository.delete(skill);
    }
}
