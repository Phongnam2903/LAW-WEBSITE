package com.lawfirm.backend.lawyer;

import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.lawyer.LawyerDtos.LawyerRequest;
import com.lawfirm.backend.lawyer.LawyerDtos.LawyerResponse;
import com.lawfirm.backend.lawyer.LawyerDtos.PublicLawyerResponse;
import com.lawfirm.backend.seo.SeoService;
import com.lawfirm.backend.seo.SeoTarget;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class LawyerController {

    private static final String EDITORS = "hasAnyRole('SUPER_ADMIN','CONTENT_CREATOR')";

    private final LawyerService service;
    private final LawyerProfileRepository profiles;
    private final SeoService seo;

    @GetMapping("/lawyers")
    public List<PublicLawyerResponse> published() {
        return profiles.findByPublishedTrueOrderByName().stream().map(p -> PublicLawyerResponse.of(p, null)).toList();
    }

    @GetMapping("/lawyers/{slug}")
    public PublicLawyerResponse published(@PathVariable String slug) {
        LawyerProfile profile = profiles.findBySlugAndPublishedTrue(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ luật sư"));
        return PublicLawyerResponse.of(profile, seo.find(SeoTarget.LAWYER, profile.getId()));
    }

    @GetMapping("/cms/lawyers")
    @PreAuthorize(EDITORS)
    public List<LawyerResponse> list() {
        return profiles.findAllByOrderByName().stream().map(LawyerResponse::of).toList();
    }

    @GetMapping("/cms/lawyers/{id}")
    @PreAuthorize(EDITORS)
    public LawyerResponse get(@PathVariable String id) {
        return LawyerResponse.of(service.get(id));
    }

    @PostMapping("/cms/lawyers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(EDITORS)
    public LawyerResponse create(@Valid @RequestBody LawyerRequest request) {
        return LawyerResponse.of(service.save(null, request));
    }

    @PutMapping("/cms/lawyers/{id}")
    @PreAuthorize(EDITORS)
    public LawyerResponse update(@PathVariable String id, @Valid @RequestBody LawyerRequest request) {
        return LawyerResponse.of(service.save(id, request));
    }
}
