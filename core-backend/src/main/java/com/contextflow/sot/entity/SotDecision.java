package com.contextflow.sot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "sot_decisions", schema = "contextflow")
@Getter
@Setter
public class SotDecision {
    @Id private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(nullable = false)
    private String title;

    @Column(name = "scope_description", nullable = false)
    private String scopeDescription;

    @Column(name = "decision_content", nullable = false)
    private String decisionContent;

    private String rationale;

    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "supersedes_decision_id", updatable = false)
    private UUID supersedesDecisionId;

    @Column(name = "confirmed_by_user_id", nullable = false, updatable = false)
    private UUID confirmedByUserId;

    @Column(name = "confirmed_at", nullable = false, updatable = false)
    private Instant confirmedAt;

    @Column(name = "source_revision", nullable = false)
    private long sourceRevision = 1L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
