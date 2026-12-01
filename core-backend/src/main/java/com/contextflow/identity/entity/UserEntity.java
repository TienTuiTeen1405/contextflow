package com.contextflow.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users", schema = "contextflow")
public class UserEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "email", nullable = false, unique = true, columnDefinition = "text")
    private String email;

    @Column(name = "password_hash", columnDefinition = "text")
    private String passwordHash;

    @Column(name = "display_name", nullable = false, columnDefinition = "text")
    private String displayName;

    @Column(name = "role", nullable = false, columnDefinition = "text")
    private String role;

    @Column(name = "status", nullable = false, columnDefinition = "text")
    private String status;

    @Column(name = "theme_preference", nullable = false, columnDefinition = "text")
    private String themePreference;

    @Column(name = "personal_intelligence_enabled", nullable = false)
    private boolean personalIntelligenceEnabled;

    @Column(name = "personal_profile_text", columnDefinition = "text")
    private String personalProfileText;

    @Column(name = "personal_instructions", columnDefinition = "text")
    private String personalInstructions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
