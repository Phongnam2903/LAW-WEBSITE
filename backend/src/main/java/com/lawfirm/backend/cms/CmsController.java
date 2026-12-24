package com.lawfirm.backend.cms;

import com.lawfirm.backend.cms.CmsDtos.BlogRequest;
import com.lawfirm.backend.cms.CmsDtos.BlogResponse;
import com.lawfirm.backend.cms.CmsDtos.CaseStudyRequest;
import com.lawfirm.backend.cms.CmsDtos.CaseStudyResponse;
import com.lawfirm.backend.cms.CmsDtos.PublishCaseStudyRequest;
import com.lawfirm.backend.cms.CmsDtos.ServiceRequest;
import com.lawfirm.backend.cms.CmsDtos.ServiceResponse;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.user.RoleName;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Editing side of the public content, drafts included. The website reads {@link PublicContentController}. */
@RestController
@RequestMapping("/cms")
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasAnyRole('SUPER_ADMIN','CONTENT_CREATOR')")
public class CmsController {

    private static final String CASE_STUDY_EDITORS = "hasAnyRole('SUPER_ADMIN','CONTENT_CREATOR','LAWYER')";

    private final CmsService service;
    private final LegalServiceRepository services;
    private final BlogRepository blogs;
    private final CaseStudyRepository caseStudies;

    @GetMapping("/services")
    public PageResponse<ServiceResponse> services(
            @PageableDefault(sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(services.findAll(pageable), s -> ServiceResponse.of(s, null));
    }

    @GetMapping("/services/{id}")
    public ServiceResponse service(@PathVariable String id) {
        return ServiceResponse.of(CmsService.found(services.findById(id)), null);
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse createService(@Valid @RequestBody ServiceRequest request) {
        return ServiceResponse.of(service.saveService(null, request), null);
    }

    @PutMapping("/services/{id}")
    public ServiceResponse updateService(@PathVariable String id, @Valid @RequestBody ServiceRequest request) {
        return ServiceResponse.of(service.saveService(id, request), null);
    }

    @DeleteMapping("/services/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteService(@PathVariable String id) {
        service.deleteService(id);
    }

    @GetMapping("/blogs")
    public PageResponse<BlogResponse> blogs(
            @PageableDefault(sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(blogs.findAll(pageable), BlogResponse::summaryOf);
    }

    @GetMapping("/blogs/{id}")
    public BlogResponse blog(@PathVariable String id) {
        return BlogResponse.of(CmsService.found(blogs.findById(id)), null);
    }

    @PostMapping("/blogs")
    @ResponseStatus(HttpStatus.CREATED)
    public BlogResponse createBlog(@Valid @RequestBody BlogRequest request) {
        return BlogResponse.of(service.saveBlog(null, request), null);
    }

    @PutMapping("/blogs/{id}")
    public BlogResponse updateBlog(@PathVariable String id, @Valid @RequestBody BlogRequest request) {
        return BlogResponse.of(service.saveBlog(id, request), null);
    }

    @DeleteMapping("/blogs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBlog(@PathVariable String id) {
        service.deleteBlog(id);
    }

    @GetMapping("/case-studies")
    @PreAuthorize(CASE_STUDY_EDITORS)
    public PageResponse<CaseStudyResponse> caseStudies(
            @PageableDefault(sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        CurrentUser user = CurrentUser.require();
        Page<CaseStudy> page = user.is(RoleName.LAWYER)
                ? caseStudies.findByAuthorId(user.id(), pageable) : caseStudies.findAll(pageable);
        return PageResponse.of(page, c -> CaseStudyResponse.of(c, null));
    }

    @GetMapping("/case-studies/{id}")
    @PreAuthorize(CASE_STUDY_EDITORS)
    public CaseStudyResponse caseStudy(@PathVariable String id) {
        return CaseStudyResponse.of(service.getCaseStudy(id), null);
    }

    @PostMapping("/case-studies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CASE_STUDY_EDITORS)
    public CaseStudyResponse createCaseStudy(@Valid @RequestBody CaseStudyRequest request) {
        return CaseStudyResponse.of(service.saveCaseStudy(null, request), null);
    }

    @PutMapping("/case-studies/{id}")
    @PreAuthorize(CASE_STUDY_EDITORS)
    public CaseStudyResponse updateCaseStudy(@PathVariable String id, @Valid @RequestBody CaseStudyRequest request) {
        return CaseStudyResponse.of(service.saveCaseStudy(id, request), null);
    }

    @PatchMapping("/case-studies/{id}/publication")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CaseStudyResponse publishCaseStudy(@PathVariable String id, @RequestBody PublishCaseStudyRequest request) {
        return CaseStudyResponse.of(service.publishCaseStudy(id, request), null);
    }

    @DeleteMapping("/case-studies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCaseStudy(@PathVariable String id) {
        service.deleteCaseStudy(id);
    }
}
