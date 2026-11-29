package com.contextflow.identity.repository;

import com.contextflow.identity.entity.PersonalSkill;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonalSkillRepository extends JpaRepository<PersonalSkill, UUID> {

    List<PersonalSkill> findAllByUserIdOrderByPriorityAscIdAsc(UUID userId);

    Optional<PersonalSkill> findByIdAndUserId(UUID id, UUID userId);
}
