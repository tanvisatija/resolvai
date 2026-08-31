package com.resolveai.knowledge;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ArticleVersionRepository extends JpaRepository<ArticleVersion, UUID> {

    List<ArticleVersion> findByArticleIdOrderByVersionNumberDesc(UUID articleId);
}
