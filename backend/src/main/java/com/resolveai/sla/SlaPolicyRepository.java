package com.resolveai.sla;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, UUID> {

    List<SlaPolicy> findByActiveTrue();

    @Query("""
            SELECT p FROM SlaPolicy p WHERE p.active = true
            AND (p.priority IS NULL OR p.priority = :priority)
            AND (p.category IS NULL OR p.category = :category)
            AND (p.customerTier IS NULL OR p.customerTier = :tier)
            ORDER BY
              CASE WHEN p.priority IS NOT NULL THEN 0 ELSE 1 END,
              CASE WHEN p.category IS NOT NULL THEN 0 ELSE 1 END,
              CASE WHEN p.customerTier IS NOT NULL THEN 0 ELSE 1 END
            """)
    List<SlaPolicy> findBestMatch(@Param("priority") String priority,
                                  @Param("category") String category,
                                  @Param("tier") String tier);
}
