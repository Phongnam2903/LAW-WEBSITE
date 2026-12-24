package com.lawfirm.backend.appointment;

import com.lawfirm.backend.appointment.AppointmentDtos.AppointmentResponse;
import com.lawfirm.backend.appointment.AppointmentDtos.CreateAppointmentRequest;
import com.lawfirm.backend.appointment.AppointmentDtos.UpdateAppointmentRequest;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.lead.LeadAccess;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/appointments")
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')")
public class AppointmentController {

    private final AppointmentService service;
    private final AppointmentRepository appointments;

    @GetMapping
    public PageResponse<AppointmentResponse> list(@RequestParam(required = false) AppointmentStatus status,
                                                  @RequestParam(required = false) String leadId,
                                                  @RequestParam(required = false) String caseId,
                                                  @RequestParam(required = false) Instant from,
                                                  @RequestParam(required = false) Instant to,
                                                  @PageableDefault(sort = "scheduledAt") Pageable pageable) {
        return PageResponse.of(appointments.search(LeadAccess.scopeOf(CurrentUser.require()), status, leadId, caseId,
                from, to, pageable), AppointmentResponse::of);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse create(@Valid @RequestBody CreateAppointmentRequest request) {
        return AppointmentResponse.of(service.create(request));
    }

    @PatchMapping("/{id}")
    public AppointmentResponse update(@PathVariable String id, @Valid @RequestBody UpdateAppointmentRequest request) {
        return AppointmentResponse.of(service.update(id, request));
    }
}
