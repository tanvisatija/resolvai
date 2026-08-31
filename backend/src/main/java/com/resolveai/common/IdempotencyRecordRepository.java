package com.resolveai.common;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, IdempotencyRecord.Pk> {

    Optional<IdempotencyRecord> findByIdempotencyKeyAndUserIdAndScope(
            String idempotencyKey, UUID userId, String scope);
}
