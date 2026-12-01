package com.contextflow.identity.controller;

import com.contextflow.identity.dto.ProfilePatchRequest;
import com.contextflow.identity.dto.UserProfileResponse;
import com.contextflow.identity.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public UserProfileResponse getCurrentProfile() {
        return profileService.getCurrentProfile();
    }

    @PatchMapping
    public UserProfileResponse updateCurrentProfile(
            @Valid @RequestBody ProfilePatchRequest request) {
        return profileService.updateCurrentProfile(request);
    }
}
