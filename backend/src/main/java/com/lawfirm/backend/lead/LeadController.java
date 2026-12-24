package com.lawfirm.backend.lead;

import com.lawfirm.backend.cases.CaseRepository;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.common.security.RateLimiter;
import com.lawfirm.backend.lead.LeadDtos.DuplicateHint;
import com.lawfirm.backend.lead.LeadDtos.InternalLeadRequest;
import com.lawfirm.backend.lead.LeadDtos.LeadDetail;
import com.lawfirm.backend.lead.LeadDtos.LeadReceipt;
import com.lawfirm.backend.lead.LeadDtos.LeadResponse;
import com.lawfirm.backend.lead.LeadDtos.NoteRequest;
import com.lawfirm.backend.lead.LeadDtos.NoteResponse;
import com.lawfirm.backend.lead.LeadDtos.PublicLeadRequest;
import com.lawfirm.backend.lead.LeadDtos.UpdateLeadRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/leads")
@RequiredArgsConstructor
public class LeadController {

    private static final String STAFF = "hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')";

    private final LeadService service;
    private final LeadAccess access;
    private final LeadRepository leads;
    private final LeadNoteRepository notes;
    private final CaseRepository cases;
    private final CaptchaVerifier captcha;
    private final RateLimiter rateLimiter;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LeadReceipt submit(@Valid @RequestBody PublicLeadRequest request, HttpServletRequest http) {
        return submit(request, null, http);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LeadReceipt submit(@Valid @RequestPart("lead") PublicLeadRequest request,
                              @RequestPart(name = "file", required = false) MultipartFile file,
                              HttpServletRequest http) {
        rateLimiter.hit("lead:" + http.getRemoteAddr(), 5, Duration.ofMinutes(10));
        if (StringUtils.hasText(request.website())) {
            // Looks like success to the bot, but nothing is stored.
            return new LeadReceipt("NH-000000");
        }
        captcha.verify(request.captchaToken());
        return new LeadReceipt(service.submit(request, file).getReferenceCode());
    }

    /** Leads taken by phone, Zalo, Facebook or referral. */
    @PostMapping("/internal")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT')")
    public LeadResponse register(@Valid @RequestBody InternalLeadRequest request) {
        return LeadResponse.of(service.register(request));
    }

    @GetMapping
    @PreAuthorize(STAFF)
    public PageResponse<LeadResponse> list(@RequestParam(required = false) LeadStatus status,
                                           @RequestParam(required = false) LeadSource source,
                                           @RequestParam(required = false) String q,
                                           @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(leads.search(LeadAccess.scopeOf(CurrentUser.require()), status, source,
                StringUtils.hasText(q) ? q.trim() : null, pageable), LeadResponse::of);
    }

    @GetMapping("/{id}")
    @PreAuthorize(STAFF)
    public LeadDetail get(@PathVariable String id) {
        Lead lead = access.get(id);
        boolean seesAll = LeadAccess.scopeOf(CurrentUser.require()) == null;
        return new LeadDetail(
                LeadResponse.of(lead),
                cases.findIdByLeadId(id).orElse(null),
                notes.findByLeadIdOrderByCreatedAtDesc(id).stream().map(NoteResponse::of).toList(),
                seesAll ? leads.findPossibleDuplicates(id, lead.getPhone(), lead.getEmail(), PageRequest.of(0, 5)).stream()
                        .map(l -> new DuplicateHint(l.getId(), l.getReferenceCode(), l.getStatus(), l.getCreatedAt()))
                        .toList() : List.of());
    }

    @PatchMapping("/{id}")
    @Transactional
    @PreAuthorize(STAFF)
    public LeadResponse update(@PathVariable String id, @Valid @RequestBody UpdateLeadRequest request) {
        return LeadResponse.of(service.update(id, request));
    }

    @PostMapping("/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(STAFF)
    public void addNote(@PathVariable String id, @Valid @RequestBody NoteRequest request) {
        service.addNote(id, request.content());
    }

    /** Deletes the personal data of a lead for good, at the client's request. */
    @DeleteMapping("/{id}/personal-data")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public void erase(@PathVariable String id) {
        service.erase(id);
    }
}
