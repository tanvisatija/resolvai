package com.resolveai.knowledge;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.resolveai.common.PageResponse;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/knowledge-articles")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @GetMapping
    public PageResponse<KnowledgeService.ArticleSummary> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return knowledgeService.list(q, status, page, size);
    }

    @GetMapping("/{id}")
    public KnowledgeService.ArticleDetail get(@PathVariable UUID id) {
        return knowledgeService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public ResponseEntity<KnowledgeService.ArticleDetail> create(
            @RequestBody KnowledgeService.CreateArticleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(knowledgeService.create(request));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public KnowledgeService.ArticleDetail publish(@PathVariable UUID id) {
        return knowledgeService.publish(id);
    }

    @PostMapping("/{id}/feedback")
    public void feedback(@PathVariable UUID id, @RequestBody FeedbackRequest request) {
        knowledgeService.feedback(id, request.helpful());
    }

    @GetMapping("/{id}/versions")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<KnowledgeService.VersionDto> versions(@PathVariable UUID id) {
        return knowledgeService.versions(id);
    }

    public record FeedbackRequest(boolean helpful) {}
}
