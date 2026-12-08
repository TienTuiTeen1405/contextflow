package com.contextflow.admin.credential.dto;

import com.contextflow.credential.dto.DeclaredTier;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminPlatformCredentialUpsertRequest {

    @NotBlank
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String apiKey;

    @NotNull private DeclaredTier declaredTier;

    private String googleCloudProjectRef;
}
