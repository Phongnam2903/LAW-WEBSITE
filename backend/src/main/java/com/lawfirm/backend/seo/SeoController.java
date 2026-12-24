package com.lawfirm.backend.seo;

import com.lawfirm.backend.seo.SeoDtos.SeoRequest;
import com.lawfirm.backend.seo.SeoDtos.SeoResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/seo")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','CONTENT_CREATOR')")
public class SeoController {

    private final SeoService service;

    /** 204 when the target has no metadata yet. */
    @GetMapping
    public ResponseEntity<SeoResponse> get(@RequestParam SeoTarget targetType, @RequestParam String targetId) {
        SeoResponse seo = service.find(targetType, targetId);
        return seo == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(seo);
    }

    @PatchMapping
    public SeoResponse save(@Valid @RequestBody SeoRequest request) {
        return service.save(request);
    }
}
