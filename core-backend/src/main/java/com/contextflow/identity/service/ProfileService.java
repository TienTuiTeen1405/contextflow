package com.contextflow.identity.service;

import com.contextflow.identity.dto.ProfilePatchRequest;
import com.contextflow.identity.dto.UserProfileResponse;

public interface ProfileService {

    UserProfileResponse getCurrentProfile();

    UserProfileResponse updateCurrentProfile(ProfilePatchRequest request);
}
