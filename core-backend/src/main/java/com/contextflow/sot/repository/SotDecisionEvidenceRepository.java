package com.contextflow.sot.repository;

import com.contextflow.sot.entity.SotDecisionEvidence;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SotDecisionEvidenceRepository extends JpaRepository<SotDecisionEvidence, UUID> {
    List<SotDecisionEvidence> findByProjectIdAndDecisionIdInOrderByCreatedAtAsc(
            UUID projectId, Collection<UUID> decisionIds);

    List<SotDecisionEvidence> findByProjectIdAndDecisionIdOrderByCreatedAtAsc(
            UUID projectId, UUID decisionId);
}
