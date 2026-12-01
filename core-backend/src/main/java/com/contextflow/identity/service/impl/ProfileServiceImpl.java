package com.contextflow.identity.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.identity.dto.ProfilePatchRequest;
import com.contextflow.identity.dto.UserProfileResponse;
import com.contextflow.identity.entity.UserEntity;
import com.contextflow.identity.mapper.UserProfileMapper;
import com.contextflow.identity.repository.UserRepository;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.identity.service.ProfileService;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileServiceImpl implements ProfileService {

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile() {
        UUID userId = currentUserProvider.getCurrentUserId();

        UserEntity user = userRepository.findById(userId).orElseThrow(ApiProblem::missing);

        return userProfileMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserProfileResponse updateCurrentProfile(ProfilePatchRequest request) {
        if (request == null) {
            throw ApiProblem.invalid("Request body is required.");
        }

        boolean hasDisplayName = request.getDisplayName() != null;
        boolean hasThemePreference = request.getThemePreference() != null;

        if (!hasDisplayName && !hasThemePreference) {
            throw ApiProblem.invalid("At least one profile field is required.");
        }

        if (hasDisplayName && request.getDisplayName().isBlank()) {
            throw ApiProblem.invalid("Display name must not be blank.");
        }

        UUID userId = currentUserProvider.getCurrentUserId();

        UserEntity user = userRepository.findById(userId).orElseThrow(ApiProblem::missing);

        userProfileMapper.updateFromPatch(request, user);
        if (hasDisplayName) {
            user.setDisplayName(request.getDisplayName().trim());
        }
        user.setUpdatedAt(Instant.now());

        return userProfileMapper.toResponse(user);
    }
}
