package com.resolveai.knowledge;

import com.resolveai.audit.AuditService;
import com.resolveai.common.BusinessException;
import com.resolveai.common.PageResponse;
import com.resolveai.common.Role;
import com.resolveai.common.SecurityUtils;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeService {

    private final KnowledgeArticleRepository articleRepository;
    private final ArticleVersionRepository versionRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public KnowledgeService(KnowledgeArticleRepository articleRepository,
                            ArticleVersionRepository versionRepository,
                            UserRepository userRepository,
                            AuditService auditService) {
        this.articleRepository = articleRepository;
        this.versionRepository = versionRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ArticleSummary> list(String q, String status, int page, int size) {
        int pageSize = Math.min(size, 100);
        String effectiveStatus = resolveListStatus(status);
        if (q != null && !q.isBlank()) {
            List<ArticleSummary> matches = articleRepository.search(q.trim(), effectiveStatus, pageSize)
                    .stream()
                    .map(this::toSummary)
                    .toList();
            return new PageResponse<>(matches, 0, pageSize, matches.size(), matches.isEmpty() ? 0 : 1);
        }
        var result = articleRepository.findByStatus(effectiveStatus,
                PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, "updatedAt")));
        return PageResponse.from(result.map(this::toSummary));
    }

    /** Prefer {@link #list(String, String, int, int)} with optional q. */
    @Deprecated
    @Transactional(readOnly = true)
    public PageResponse<ArticleSummary> list(String status, int page, int size) {
        return list(null, status, page, size);
    }

    @Transactional(readOnly = true)
    public List<ArticleSummary> search(String query, int limit) {
        String status = SecurityUtils.currentRole() == Role.CUSTOMER ? "PUBLISHED" : null;
        return articleRepository.search(query, status, limit).stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public ArticleDetail get(UUID id) {
        KnowledgeArticle article = articleRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Article not found"));
        if (!canView(article)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Cannot view article");
        }
        return toDetail(article);
    }

    @Transactional
    public ArticleDetail create(CreateArticleRequest request) {
        User author = userRepository.findById(SecurityUtils.currentUserId()).orElseThrow();
        KnowledgeArticle article = new KnowledgeArticle();
        article.setTitle(request.title());
        article.setSummary(request.summary());
        article.setContent(request.content());
        article.setProduct(request.product());
        article.setCategory(request.category());
        article.setAuthor(author);
        article.setStatus("DRAFT");
        if (request.tags() != null) {
            article.getTags().addAll(request.tags());
        }
        article = articleRepository.save(article);
        saveVersion(article, author);
        return toDetail(article);
    }

    @Transactional
    public ArticleDetail update(UUID id, UpdateArticleRequest request) {
        KnowledgeArticle article = articleRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Article not found"));
        User editor = userRepository.findById(SecurityUtils.currentUserId()).orElseThrow();
        if (request.title() != null) article.setTitle(request.title());
        if (request.summary() != null) article.setSummary(request.summary());
        if (request.content() != null) article.setContent(request.content());
        article.setCurrentVersion(article.getCurrentVersion() + 1);
        article = articleRepository.save(article);
        saveVersion(article, editor);
        return toDetail(article);
    }

    @Transactional
    public ArticleDetail publish(UUID id) {
        KnowledgeArticle article = articleRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Article not found"));
        article.setStatus("PUBLISHED");
        article.setPublishedAt(Instant.now());
        article.setReviewer(userRepository.findById(SecurityUtils.currentUserId()).orElseThrow());
        article = articleRepository.save(article);
        auditService.log(SecurityUtils.currentUserId(), "ARTICLE_PUBLISHED", "KnowledgeArticle", id,
                null, Map.of("status", "PUBLISHED"), "Published article: " + article.getTitle());
        return toDetail(article);
    }

    @Transactional
    public void feedback(UUID id, boolean helpful) {
        KnowledgeArticle article = articleRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Article not found"));
        if (helpful) article.incrementHelpful();
        else article.incrementNotHelpful();
        articleRepository.save(article);
    }

    @Transactional(readOnly = true)
    public List<VersionDto> versions(UUID id) {
        return versionRepository.findByArticleIdOrderByVersionNumberDesc(id).stream()
                .map(v -> new VersionDto(v.getVersionNumber(), v.getTitle(), v.getChangedBy().getEmail(),
                        v.getCreatedAt()))
                .toList();
    }

    private void saveVersion(KnowledgeArticle article, User changedBy) {
        ArticleVersion version = new ArticleVersion();
        version.setArticle(article);
        version.setVersionNumber(article.getCurrentVersion());
        version.setTitle(article.getTitle());
        version.setContent(article.getContent());
        version.setChangedBy(changedBy);
        versionRepository.save(version);
    }

    private String resolveListStatus(String status) {
        if (SecurityUtils.currentRole() == Role.CUSTOMER) {
            return "PUBLISHED";
        }
        return status != null ? status : "PUBLISHED";
    }

    private boolean canView(KnowledgeArticle article) {
        if ("PUBLISHED".equals(article.getStatus())) return true;
        Role role = SecurityUtils.currentRole();
        return role == Role.SUPPORT_MANAGER || role == Role.ADMINISTRATOR;
    }

    private ArticleSummary toSummary(KnowledgeArticle a) {
        return new ArticleSummary(a.getId(), a.getTitle(), a.getSummary(), a.getStatus(),
                a.getCategory(), a.getProduct(), a.getCurrentVersion(), a.getPublishedAt());
    }

    private ArticleDetail toDetail(KnowledgeArticle a) {
        a.incrementViewCount();
        articleRepository.save(a);
        return new ArticleDetail(toSummary(a), a.getContent(), a.getTags(),
                a.getHelpfulCount(), a.getNotHelpfulCount());
    }

    public record CreateArticleRequest(String title, String summary, String content,
                                       String product, String category, List<String> tags) {}

    public record UpdateArticleRequest(String title, String summary, String content) {}

    public record ArticleSummary(UUID id, String title, String summary, String status,
                                 String category, String product, int version, Instant publishedAt) {}

    public record ArticleDetail(ArticleSummary summary, String content, java.util.Set<String> tags,
                                int helpfulCount, int notHelpfulCount) {}

    public record VersionDto(int versionNumber, String title, String changedBy, Instant createdAt) {}
}
