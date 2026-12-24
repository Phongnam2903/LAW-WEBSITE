package com.lawfirm.backend.cms;

import com.lawfirm.backend.seo.SeoDtos.SeoResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Content bodies are Markdown; the website renders them without allowing raw HTML. */
public final class CmsDtos {

    private static final String SLUG = "^([a-z0-9]+(-[a-z0-9]+)*)?$";
    private static final String SLUG_MESSAGE = "Đường dẫn chỉ gồm chữ thường không dấu, số và dấu gạch nối";

    private CmsDtos() {
    }

    /** An empty slug is generated from the title. */
    public record ServiceRequest(@NotBlank @Size(max = 255) String title,
                                 @Size(max = 200) @Pattern(regexp = SLUG, message = SLUG_MESSAGE) String slug,
                                 @NotNull ServiceCategory category, @Size(max = 500) String summary,
                                 @NotBlank @Size(max = 15000) String description, boolean isPublished) {
    }

    public record BlogRequest(@NotBlank @Size(max = 255) String title,
                              @Size(max = 200) @Pattern(regexp = SLUG, message = SLUG_MESSAGE) String slug,
                              @Size(max = 500) String summary, @NotBlank @Size(max = 200000) String content,
                              boolean isPublished) {
    }

    public record CaseStudyRequest(@NotBlank @Size(max = 255) String title,
                                   @Size(max = 200) @Pattern(regexp = SLUG, message = SLUG_MESSAGE) String slug,
                                   @NotBlank @Size(max = 15000) String background,
                                   @NotBlank @Size(max = 15000) String challenges,
                                   @NotBlank @Size(max = 15000) String legalStrategy,
                                   @NotBlank @Size(max = 15000) String outcomes) {
    }

    /** {@code anonymizationConfirmed} is the reviewer's statement that no client can be identified. */
    public record PublishCaseStudyRequest(boolean isPublished, boolean anonymizationConfirmed) {
    }

    public record ServiceResponse(String id, String title, String slug, ServiceCategory category, String summary,
                                  String description, boolean isPublished, Instant updatedAt, SeoResponse seo) {
        static ServiceResponse of(LegalService s, SeoResponse seo) {
            return new ServiceResponse(s.getId(), s.getTitle(), s.getSlug(), s.getCategory(), s.getSummary(),
                    s.getDescription(), s.isPublished(), s.getUpdatedAt(), seo);
        }
    }

    public record BlogResponse(String id, String title, String slug, String summary, String content, String authorName,
                               boolean isPublished, Instant publishedAt, Instant updatedAt, SeoResponse seo) {
        static BlogResponse of(Blog b, SeoResponse seo) {
            return new BlogResponse(b.getId(), b.getTitle(), b.getSlug(), b.getSummary(), b.getContent(),
                    b.getAuthor().getFullName(), b.isPublished(), b.getPublishedAt(), b.getUpdatedAt(), seo);
        }

        /** List items leave the body out. */
        static BlogResponse summaryOf(Blog b) {
            return new BlogResponse(b.getId(), b.getTitle(), b.getSlug(), b.getSummary(), null,
                    b.getAuthor().getFullName(), b.isPublished(), b.getPublishedAt(), b.getUpdatedAt(), null);
        }
    }

    public record CaseStudyResponse(String id, String title, String slug, String background, String challenges,
                                    String legalStrategy, String outcomes, boolean isPublished, Instant approvedAt,
                                    Instant updatedAt, SeoResponse seo) {
        static CaseStudyResponse of(CaseStudy c, SeoResponse seo) {
            return new CaseStudyResponse(c.getId(), c.getTitle(), c.getSlug(), c.getBackground(), c.getChallenges(),
                    c.getLegalStrategy(), c.getOutcomes(), c.isPublished(), c.getApprovedAt(), c.getUpdatedAt(), seo);
        }
    }
}
