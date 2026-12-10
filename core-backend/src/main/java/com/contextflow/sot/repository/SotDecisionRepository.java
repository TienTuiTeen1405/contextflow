package com.contextflow.sot.repository;

import com.contextflow.sot.entity.SotDecision;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface SotDecisionRepository extends JpaRepository<SotDecision, UUID> {
    List<SotDecision> findByProjectIdAndStatusOrderByConfirmedAtDesc(UUID projectId, String status);

    List<SotDecision> findByProjectIdOrderByConfirmedAtDesc(UUID projectId);

    List<SotDecision> findByProjectIdAndStatusInOrderByConfirmedAtDesc(
            UUID projectId, Collection<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SotDecision> findForUpdateByIdAndProjectId(UUID id, UUID projectId);

    boolean existsByProjectIdAndSupersedesDecisionId(UUID projectId, UUID supersedesDecisionId);
}
