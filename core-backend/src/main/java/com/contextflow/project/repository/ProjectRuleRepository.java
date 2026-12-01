package com.contextflow.project.repository;

import com.contextflow.project.entity.ProjectRule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRuleRepository extends JpaRepository<ProjectRule, UUID> {
    Optional<ProjectRule> findByIdAndProjectId(UUID id, UUID projectId);

    List<ProjectRule> findByProjectIdOrderByEnforcementLevelAscPriorityAscIdAsc(UUID projectId);
}
