package com.contextflow.project.repository;

import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.entity.Project;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    Page<Project> findByOwnerUserIdAndStatusIn(
            UUID ownerUserId, Collection<ProjectStatus> statuses, Pageable pageable);

    Optional<Project> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findForUpdateByIdAndOwnerUserId(UUID id, UUID ownerUserId);
}
