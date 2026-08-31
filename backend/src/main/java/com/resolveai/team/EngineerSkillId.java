package com.resolveai.team;

import java.io.Serializable;
import java.util.UUID;

public record EngineerSkillId(UUID userId, UUID skillId) implements Serializable {}
