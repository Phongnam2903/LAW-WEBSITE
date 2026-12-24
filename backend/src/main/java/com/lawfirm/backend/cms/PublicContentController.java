package com.lawfirm.backend.cms;

import com.lawfirm.backend.cms.CmsDtos.BlogResponse;
import com.lawfirm.backend.cms.CmsDtos.CaseStudyResponse;
import com.lawfirm.backend.cms.CmsDtos.ServiceResponse;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.seo.SeoService;
import com.lawfirm.backend.seo.SeoTarget;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** What visitors read: published content only. A draft answers 404 like a page that never existed. */
@RestController
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicContentController {

    private final LegalServiceRepository services;
    private final BlogRepository blogs;
    private final CaseStudyRepository caseStudies;
    private final SeoService seo;

    /** Published content whose title, summary or text contains {@code q}. */
    public record SearchResult(List<ServiceResponse> services, List<BlogResponse> blogs, List<CaseStudyResponse> caseStudies) {
    }

    @GetMapping("/search")
    public SearchResult search(@RequestParam String q) {
        String term = q.trim();
        if (term.length() < 2 || term.length() > 100) {
            throw BusinessRuleException.badRequest("Từ khóa cần 2-100 ký tự");
        }
        Limit limit = Limit.of(10);
        return new SearchResult(services.search(term, limit).stream().map(s -> ServiceResponse.of(s, null)).toList(),
                blogs.search(term, limit).stream().map(BlogResponse::summaryOf).toList(),
                caseStudies.search(term, limit).stream().map(c -> CaseStudyResponse.of(c, null)).toList());
    }

    @GetMapping("/services")
    public List<ServiceResponse> services(@RequestParam(required = false) ServiceCategory category) {
        return (category == null ? services.findByPublishedTrueOrderByTitle()
                : services.findByPublishedTrueAndCategoryOrderByTitle(category))
                .stream().map(s -> ServiceResponse.of(s, null)).toList();
    }

    @GetMapping("/services/{slug}")
    public ServiceResponse service(@PathVariable String slug) {
        LegalService item = CmsService.found(services.findBySlugAndPublishedTrue(slug));
        return ServiceResponse.of(item, seo.find(SeoTarget.SERVICE, item.getId()));
    }

    @GetMapping("/blogs")
    public PageResponse<BlogResponse> blogs(
            @PageableDefault(sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(blogs.findByPublishedTrue(pageable), BlogResponse::summaryOf);
    }

    @GetMapping("/blogs/{slug}")
    public BlogResponse blog(@PathVariable String slug) {
        Blog item = CmsService.found(blogs.findBySlugAndPublishedTrue(slug));
        return BlogResponse.of(item, seo.find(SeoTarget.BLOG, item.getId()));
    }

    @GetMapping("/case-studies")
    public PageResponse<CaseStudyResponse> caseStudies(
            @PageableDefault(sort = "approvedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(caseStudies.findByPublishedTrue(pageable), c -> CaseStudyResponse.of(c, null));
    }

    @GetMapping("/case-studies/{slug}")
    public CaseStudyResponse caseStudy(@PathVariable String slug) {
        CaseStudy item = CmsService.found(caseStudies.findBySlugAndPublishedTrue(slug));
        return CaseStudyResponse.of(item, seo.find(SeoTarget.CASE_STUDY, item.getId()));
    }
}
