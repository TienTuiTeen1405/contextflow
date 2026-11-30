package com.contextflow.project.repository;

import com.contextflow.project.entity.ProjectSkill;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectSkillRepository extends JpaRepository<ProjectSkill, UUID> {
    Optional<ProjectSkill> findByIdAndProjectId(UUID id, UUID projectId);

    List<ProjectSkill> findByProjectIdOrderByPriorityAscIdAsc(UUID projectId);
}
