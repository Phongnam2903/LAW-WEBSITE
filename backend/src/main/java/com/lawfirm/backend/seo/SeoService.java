package com.lawfirm.backend.seo;

import com.lawfirm.backend.seo.SeoDtos.SeoRequest;
import com.lawfirm.backend.seo.SeoDtos.SeoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SeoService {

    private final SeoRepository seo;

    /** Null when nothing was configured for the target. */
    public SeoResponse find(SeoTarget type, String targetId) {
        return seo.findByTargetTypeAndTargetId(type, targetId).map(SeoResponse::of).orElse(null);
    }

    @Transactional
    public SeoResponse save(SeoRequest request) {
        SeoMetadata metadata = seo.findByTargetTypeAndTargetId(request.targetType(), request.targetId())
                .orElseGet(() -> {
                    SeoMetadata created = new SeoMetadata();
                    created.setTargetType(request.targetType());
                    created.setTargetId(request.targetId());
                    return created;
                });
        metadata.setMetaTitle(blankToNull(request.metaTitle()));
        metadata.setMetaDescription(blankToNull(request.metaDescription()));
        metadata.setCanonicalUrl(blankToNull(request.canonicalUrl()));
        metadata.setOgTitle(blankToNull(request.ogTitle()));
        metadata.setOgDescription(blankToNull(request.ogDescription()));
        metadata.setOgImageUrl(blankToNull(request.ogImageUrl()));
        return SeoResponse.of(seo.save(metadata));
    }

    @Transactional
    public void delete(SeoTarget type, String targetId) {
        seo.deleteByTargetTypeAndTargetId(type, targetId);
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
