package com.contextflow.project.entity;

import com.contextflow.project.dto.RuleEnforcementLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "project_rules", schema = "contextflow")
@Getter
@Setter
public class ProjectRule extends ProjectInstruction {
    @Enumerated(EnumType.STRING)
    @Column(name = "enforcement_level", nullable = false)
    private RuleEnforcementLevel enforcementLevel;
}
