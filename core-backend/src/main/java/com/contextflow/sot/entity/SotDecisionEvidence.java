package com.contextflow.sot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "sot_decision_evidences", schema = "contextflow")
@Getter
@Setter
public class SotDecisionEvidence {
    @Id private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "decision_id", nullable = false, updatable = false)
    private UUID decisionId;

    @Column(name = "evidence_kind", nullable = false, updatable = false)
    private String evidenceKind;

    @Column(name = "evidence_source_id", nullable = false, updatable = false)
    private UUID evidenceSourceId;

    @Column(name = "display_label", updatable = false)
    private String displayLabel;

    @Column(name = "evidence_status", nullable = false)
    private String evidenceStatus = "AVAILABLE";

    @Column(name = "tombstone_id")
    private UUID tombstoneId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
