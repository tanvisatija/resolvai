package com.resolveai.knowledge;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface KnowledgeArticleRepository extends JpaRepository<KnowledgeArticle, UUID> {

    Page<KnowledgeArticle> findByStatus(String status, Pageable pageable);

    @Query(value = """
            SELECT * FROM knowledge_articles ka
            WHERE (:status IS NULL OR ka.status = :status)
            AND (
              ka.search_vector @@ plainto_tsquery('english', :query)
              OR similarity(ka.title, :query) > 0.2
            )
            ORDER BY ts_rank(ka.search_vector, plainto_tsquery('english', :query)) DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<KnowledgeArticle> search(@Param("query") String query,
                                  @Param("status") String status,
                                  @Param("limit") int limit);
}
