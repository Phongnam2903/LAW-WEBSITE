package com.lawfirm.backend.appointment;

import com.lawfirm.backend.appointment.AppointmentDtos.CreateAppointmentRequest;
import com.lawfirm.backend.appointment.AppointmentDtos.UpdateAppointmentRequest;
import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.cases.CaseAccess;
import com.lawfirm.backend.cases.CaseStatus;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.lead.LeadStatus;
import com.lawfirm.backend.notification.NotificationService;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final DateTimeFormatter OFFICE_TIME =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final AppointmentRepository appointments;
    private final LeadAccess leadAccess;
    private final CaseAccess caseAccess;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;

    @Transactional
    public Appointment create(CreateAppointmentRequest request) {
        if (StringUtils.hasText(request.leadId()) == StringUtils.hasText(request.caseId())) {
            throw BusinessRuleException.badRequest("Lịch hẹn phải gắn với một yêu cầu tư vấn hoặc một hồ sơ");
        }
        requireFuture(request.scheduledAt());
        Appointment appointment = new Appointment();
        if (StringUtils.hasText(request.leadId())) {
            appointment.setLead(leadAccess.get(request.leadId()));
            LeadStatus status = appointment.getLead().getStatus();
            if (status == LeadStatus.LOST || status == LeadStatus.CONVERTED) {
                throw BusinessRuleException.conflict("Yêu cầu tư vấn đã đóng hoặc đã chuyển thành hồ sơ");
            }
        } else {
            appointment.setLegalCase(caseAccess.get(request.caseId()));
            if (appointment.getLegalCase().getStatus() == CaseStatus.CLOSED) {
                throw BusinessRuleException.conflict("Hồ sơ đã đóng");
            }
        }
        appointment.setType(request.appointmentType());
        appointment.setScheduledAt(request.scheduledAt());
        appointment.setLocationOrLink(request.locationOrLink());
        appointment.setNotes(request.notes());
        appointment.setCreatedBy(users.getReferenceById(CurrentUser.require().id()));
        appointments.save(appointment);
        audit.record("CREATE", "APPOINTMENT", appointment.getId(), null, snapshot(appointment));
        notifyOthers(appointment, "Lịch hẹn mới lúc ");
        return appointment;
    }

    @Transactional
    public Appointment update(String id, UpdateAppointmentRequest request) {
        Appointment appointment = get(id);
        Map<String, Object> before = snapshot(appointment);
        Instant previousTime = appointment.getScheduledAt();
        AppointmentStatus current = appointment.getStatus();
        if (request.changesDetails() && current.targets().isEmpty()) {
            throw BusinessRuleException.conflict("Lịch hẹn đã kết thúc hoặc đã hủy");
        }
        if (request.scheduledAt() != null && !request.scheduledAt().equals(previousTime)) {
            requireFuture(request.scheduledAt());
            appointment.setScheduledAt(request.scheduledAt());
        }
        if (request.appointmentType() != null) {
            appointment.setType(request.appointmentType());
        }
        if (request.locationOrLink() != null) {
            appointment.setLocationOrLink(request.locationOrLink());
        }
        if (request.notes() != null) {
            appointment.setNotes(request.notes());
        }
        if (request.status() != null && request.status() != current) {
            if (!current.targets().contains(request.status())) {
                throw BusinessRuleException.conflict("Không thể chuyển lịch hẹn từ " + current + " sang " + request.status());
            }
            appointment.setStatus(request.status());
        }
        Map<String, Object> after = snapshot(appointment);
        if (!before.equals(after)) {
            audit.record("UPDATE", "APPOINTMENT", id, before, after);
            if (appointment.getStatus() == AppointmentStatus.CANCELED) {
                notifyOthers(appointment, "Đã hủy lịch hẹn lúc ");
            } else if (!appointment.getScheduledAt().equals(previousTime)) {
                notifyOthers(appointment, "Lịch hẹn được dời sang ");
            }
        }
        return appointment;
    }

    public Appointment get(String id) {
        Appointment appointment = appointments.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch hẹn"));
        // Whoever may open the lead or case may open its appointments; these throw 404 otherwise.
        if (appointment.getLead() != null) {
            leadAccess.get(appointment.getLead().getId());
        } else {
            caseAccess.get(appointment.getLegalCase().getId());
        }
        return appointment;
    }

    private void notifyOthers(Appointment appointment, String prefix) {
        Collection<User> responsible = appointment.getLegalCase() != null
                ? appointment.getLegalCase().getLawyers()
                : appointment.getLead().getAssignedTo() == null ? List.of() : List.of(appointment.getLead().getAssignedTo());
        String self = CurrentUser.require().id();
        notifications.notify(responsible.stream().filter(u -> !u.getId().equals(self)).toList(), "APPOINTMENT",
                prefix + OFFICE_TIME.format(appointment.getScheduledAt()), "/admin/appointments");
    }

    private static void requireFuture(Instant time) {
        if (time.isBefore(Instant.now())) {
            throw BusinessRuleException.badRequest("Thời gian hẹn phải ở tương lai");
        }
    }

    private static Map<String, Object> snapshot(Appointment a) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("status", a.getStatus());
        values.put("type", a.getType());
        values.put("scheduledAt", a.getScheduledAt());
        values.put("locationOrLink", a.getLocationOrLink());
        return values;
    }
}
