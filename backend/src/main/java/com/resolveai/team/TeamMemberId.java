package com.resolveai.team;

import java.io.Serializable;
import java.util.UUID;

public record TeamMemberId(UUID teamId, UUID userId) implements Serializable {}
