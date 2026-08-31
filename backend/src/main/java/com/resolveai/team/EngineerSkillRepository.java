package com.resolveai.team;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EngineerSkillRepository extends JpaRepository<EngineerSkill, EngineerSkillId> {

    List<EngineerSkill> findByUserId(UUID userId);
}
