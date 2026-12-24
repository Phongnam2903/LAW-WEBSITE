package com.lawfirm.backend.seo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class SeoDtos {

    private static final String HTTP_URL = "^(https?://\\S+)?$";

    private SeoDtos() {
    }

    /** Replaces the whole record; an empty field means the page falls back to its own title and summary. */
    public record SeoRequest(
            @NotNull SeoTarget targetType,
            @NotBlank String targetId,
            @Size(max = 255) String metaTitle,
            @Size(max = 500) String metaDescription,
            @Size(max = 512) @Pattern(regexp = HTTP_URL, message = "URL không hợp lệ") String canonicalUrl,
            @Size(max = 255) String ogTitle,
            @Size(max = 500) String ogDescription,
            @Size(max = 512) @Pattern(regexp = HTTP_URL, message = "URL không hợp lệ") String ogImageUrl) {
    }

    public record SeoResponse(String metaTitle, String metaDescription, String canonicalUrl, String ogTitle,
                              String ogDescription, String ogImageUrl) {
        static SeoResponse of(SeoMetadata s) {
            return new SeoResponse(s.getMetaTitle(), s.getMetaDescription(), s.getCanonicalUrl(), s.getOgTitle(),
                    s.getOgDescription(), s.getOgImageUrl());
        }
    }
}
