package com.contextflow.identity.controller;

import com.contextflow.identity.dto.PersonalIntelligenceResponse;
import com.contextflow.identity.dto.PersonalIntelligenceUpdateRequest;
import com.contextflow.identity.dto.SkillCreateRequest;
import com.contextflow.identity.dto.SkillPatchRequest;
import com.contextflow.identity.dto.SkillResponse;
import com.contextflow.identity.service.PersonalSkillService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class PersonalIntelligenceController {

    private final PersonalSkillService personalSkillService;

    @GetMapping("/personal-intelligence")
    public PersonalIntelligenceResponse getPersonalIntelligence() {
        return personalSkillService.getPersonalIntelligence();
    }

    @PutMapping("/personal-intelligence")
    public PersonalIntelligenceResponse updatePersonalIntelligence(
            @Valid @RequestBody PersonalIntelligenceUpdateRequest request) {
        return personalSkillService.updatePersonalIntelligence(request);
    }

    @PostMapping("/personal-skills")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillResponse createSkill(@Valid @RequestBody SkillCreateRequest request) {
        return personalSkillService.createSkill(request);
    }

    @PatchMapping("/personal-skills/{skillId}")
    public SkillResponse updateSkill(
            @PathVariable UUID skillId, @Valid @RequestBody SkillPatchRequest request) {
        return personalSkillService.updateSkill(skillId, request);
    }

    @DeleteMapping("/personal-skills/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(@PathVariable UUID skillId) {
        personalSkillService.deleteSkill(skillId);
    }
}
