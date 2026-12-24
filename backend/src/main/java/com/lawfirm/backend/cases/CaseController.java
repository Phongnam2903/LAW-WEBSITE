package com.lawfirm.backend.cases;

import com.lawfirm.backend.cases.CaseDtos.ActivityRequest;
import com.lawfirm.backend.cases.CaseDtos.ActivityResponse;
import com.lawfirm.backend.cases.CaseDtos.CaseDetail;
import com.lawfirm.backend.cases.CaseDtos.CaseResponse;
import com.lawfirm.backend.cases.CaseDtos.ConvertLeadRequest;
import com.lawfirm.backend.cases.CaseDtos.MessageRequest;
import com.lawfirm.backend.cases.CaseDtos.MessageResponse;
import com.lawfirm.backend.cases.CaseDtos.UpdateCaseRequest;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.lead.LeadDtos.LeadResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/cases")
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')")
public class CaseController {

    private final CaseService service;
    private final CaseAccess access;
    private final CaseRepository cases;
    private final CaseActivityRepository activities;
    private final CaseMessageService messages;

    @GetMapping
    public PageResponse<CaseResponse> list(@RequestParam(required = false) CaseStatus status,
                                           @RequestParam(required = false) String q,
                                           @PageableDefault(sort = "openedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(cases.search(LeadAccess.scopeOf(CurrentUser.require()), status,
                StringUtils.hasText(q) ? q.trim() : null, pageable), CaseResponse::of);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT')")
    public CaseResponse openFromLead(@Valid @RequestBody ConvertLeadRequest request) {
        return CaseResponse.of(service.openFromLead(request));
    }

    @GetMapping("/{id}")
    public CaseDetail get(@PathVariable String id) {
        LegalCase legalCase = access.get(id);
        return new CaseDetail(CaseResponse.of(legalCase), LeadResponse.of(legalCase.getLead()),
                activities.findByCaseIdOrderByCreatedAtDesc(id).stream().map(ActivityResponse::of).toList());
    }

    @PatchMapping("/{id}")
    public CaseResponse update(@PathVariable String id, @Valid @RequestBody UpdateCaseRequest request) {
        return CaseResponse.of(service.update(id, request));
    }

    @PostMapping("/{id}/activities")
    @ResponseStatus(HttpStatus.CREATED)
    public void addActivity(@PathVariable String id, @Valid @RequestBody ActivityRequest request) {
        service.addActivity(id, request.type(), request.details());
    }

    @GetMapping("/{id}/messages")
    public List<MessageResponse> messages(@PathVariable String id) {
        return messages.list(access.get(id).getId()).stream().map(MessageResponse::of).toList();
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public void sendMessage(@PathVariable String id, @Valid @RequestBody MessageRequest request) {
        messages.sendFromStaff(id, request.content());
    }
}
