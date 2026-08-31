import type { KnowledgeArticle } from "./types";

export interface BackendArticleSummary {
  id: string;
  title: string;
  summary?: string;
  status: KnowledgeArticle["status"] | string;
  category?: string;
  product?: string;
  version?: number;
  publishedAt?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface BackendArticleDetail {
  summary: BackendArticleSummary;
  content?: string;
  tags?: string[];
  helpfulCount?: number;
  notHelpfulCount?: number;
}

export function normalizeArticle(
  raw: BackendArticleSummary | BackendArticleDetail | KnowledgeArticle
): KnowledgeArticle {
  if ("summary" in raw && raw.summary && typeof raw.summary === "object") {
    const detail = raw as BackendArticleDetail;
    const s = detail.summary;
    return {
      id: s.id,
      title: s.title,
      summary: s.summary,
      content: detail.content,
      category: s.category,
      status: (s.status as KnowledgeArticle["status"]) ?? "PUBLISHED",
      helpfulCount: detail.helpfulCount,
      notHelpfulCount: detail.notHelpfulCount,
      updatedAt: s.updatedAt ?? s.publishedAt ?? s.createdAt ?? new Date(0).toISOString(),
      createdAt: s.createdAt ?? s.publishedAt ?? new Date(0).toISOString(),
    };
  }

  const article = raw as BackendArticleSummary & Partial<KnowledgeArticle>;
  return {
    id: article.id,
    title: article.title,
    summary: article.summary,
    content: article.content,
    category: article.category,
    status: (article.status as KnowledgeArticle["status"]) ?? "PUBLISHED",
    helpfulCount: article.helpfulCount,
    notHelpfulCount: article.notHelpfulCount,
    updatedAt:
      article.updatedAt ??
      article.publishedAt ??
      article.createdAt ??
      new Date(0).toISOString(),
    createdAt: article.createdAt ?? article.publishedAt ?? new Date(0).toISOString(),
  };
}

export function normalizeArticlePage(page: {
  content: Array<BackendArticleSummary | KnowledgeArticle>;
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}) {
  return {
    ...page,
    content: page.content.map((item) => normalizeArticle(item)),
  };
}
