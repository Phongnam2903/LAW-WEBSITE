package com.lawfirm.backend.cms;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.cms.CmsDtos.BlogRequest;
import com.lawfirm.backend.cms.CmsDtos.CaseStudyRequest;
import com.lawfirm.backend.cms.CmsDtos.PublishCaseStudyRequest;
import com.lawfirm.backend.cms.CmsDtos.ServiceRequest;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.common.util.Slugs;
import com.lawfirm.backend.seo.SeoService;
import com.lawfirm.backend.seo.SeoTarget;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;

@Service
@RequiredArgsConstructor
public class CmsService {

    private final LegalServiceRepository services;
    private final BlogRepository blogs;
    private final CaseStudyRepository caseStudies;
    private final UserRepository users;
    private final SeoService seo;
    private final AuditService audit;

    /** A null id creates; otherwise the item is replaced. */
    @Transactional
    public LegalService saveService(String id, ServiceRequest request) {
        LegalService item = id == null ? new LegalService() : found(services.findById(id));
        item.setTitle(request.title().trim());
        item.setSlug(chooseSlug(request.slug(), request.title(), item.getId(), services::existsBySlugAndIdNot));
        item.setCategory(request.category());
        item.setSummary(request.summary());
        item.setDescription(request.description());
        auditSave("SERVICE", id, item.getId(), item.isPublished(), request.isPublished());
        item.setPublished(request.isPublished());
        return services.save(item);
    }

    @Transactional
    public Blog saveBlog(String id, BlogRequest request) {
        Blog item = id == null ? new Blog() : found(blogs.findById(id));
        if (id == null) {
            item.setAuthor(users.getReferenceById(CurrentUser.require().id()));
        }
        item.setTitle(request.title().trim());
        item.setSlug(chooseSlug(request.slug(), request.title(), item.getId(), blogs::existsBySlugAndIdNot));
        item.setSummary(request.summary());
        item.setContent(request.content());
        auditSave("BLOG", id, item.getId(), item.isPublished(), request.isPublished());
        item.setPublished(request.isPublished());
        if (request.isPublished() && item.getPublishedAt() == null) {
            item.setPublishedAt(Instant.now());
        }
        return blogs.save(item);
    }

    /** Any edit withdraws the approval, and with it the public page, until an administrator reviews again. */
    @Transactional
    public CaseStudy saveCaseStudy(String id, CaseStudyRequest request) {
        CaseStudy item = id == null ? new CaseStudy() : getCaseStudy(id);
        if (id == null) {
            item.setAuthor(users.getReferenceById(CurrentUser.require().id()));
        }
        item.setTitle(request.title().trim());
        item.setSlug(chooseSlug(request.slug(), request.title(), item.getId(), caseStudies::existsBySlugAndIdNot));
        item.setBackground(request.background());
        item.setChallenges(request.challenges());
        item.setLegalStrategy(request.legalStrategy());
        item.setOutcomes(request.outcomes());
        auditSave("CASE_STUDY", id, item.getId(), item.isPublished(), false);
        withdraw(item);
        return caseStudies.save(item);
    }

    @Transactional
    public CaseStudy publishCaseStudy(String id, PublishCaseStudyRequest request) {
        CaseStudy item = getCaseStudy(id);
        boolean before = item.isPublished();
        if (request.isPublished()) {
            if (!request.anonymizationConfirmed()) {
                throw BusinessRuleException.badRequest("Cần xác nhận nội dung đã được ẩn danh");
            }
            item.setPublished(true);
            item.setApprovedBy(CurrentUser.require().id());
            item.setApprovedAt(Instant.now());
        } else {
            withdraw(item);
        }
        audit.record("PUBLISH", "CASE_STUDY", id, Map.of("published", before), Map.of("published", item.isPublished()));
        return item;
    }

    /** A lawyer contributes case studies but sees and edits only their own. */
    public CaseStudy getCaseStudy(String id) {
        CurrentUser user = CurrentUser.require();
        return found(caseStudies.findById(id)
                .filter(c -> !user.is(RoleName.LAWYER) || c.getAuthor().getId().equals(user.id())));
    }

    @Transactional
    public void deleteService(String id) {
        services.delete(found(services.findById(id)));
        afterDelete(SeoTarget.SERVICE, id);
    }

    @Transactional
    public void deleteBlog(String id) {
        blogs.delete(found(blogs.findById(id)));
        afterDelete(SeoTarget.BLOG, id);
    }

    @Transactional
    public void deleteCaseStudy(String id) {
        caseStudies.delete(getCaseStudy(id));
        afterDelete(SeoTarget.CASE_STUDY, id);
    }

    private void afterDelete(SeoTarget type, String id) {
        seo.delete(type, id);
        audit.record("DELETE", type.name(), id, null, null);
    }

    private void auditSave(String type, String requestedId, String id, boolean wasPublished, boolean isPublished) {
        audit.record(requestedId == null ? "CREATE" : "UPDATE", type, id,
                requestedId == null ? null : Map.of("published", wasPublished), Map.of("published", isPublished));
    }

    private static void withdraw(CaseStudy item) {
        item.setPublished(false);
        item.setApprovedBy(null);
        item.setApprovedAt(null);
    }

    /** A slug typed by the editor must be free; a generated one gets a number when taken. */
    private static String chooseSlug(String requested, String title, String id, BiPredicate<String, String> taken) {
        if (!StringUtils.hasText(requested)) {
            return Slugs.unique(title, slug -> taken.test(slug, id));
        }
        if (taken.test(requested, id)) {
            throw BusinessRuleException.conflict("Đường dẫn này đã được dùng");
        }
        return requested;
    }

    static <T> T found(Optional<T> item) {
        return item.orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nội dung"));
    }
}
