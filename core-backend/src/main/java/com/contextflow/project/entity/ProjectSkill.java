package com.contextflow.project.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "project_skills", schema = "contextflow")
@Getter
@Setter
public class ProjectSkill extends ProjectInstruction {
    private String description;
}
