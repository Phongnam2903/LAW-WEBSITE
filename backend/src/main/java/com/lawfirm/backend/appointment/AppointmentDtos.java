package com.lawfirm.backend.appointment;

import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.user.UserDtos.UserSummary;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class AppointmentDtos {

    private AppointmentDtos() {
    }

    /** Without {@code allowOverlap}, a time at which the lawyer is already booked answers 409. */
    public record CreateAppointmentRequest(String leadId, String caseId, @NotNull AppointmentType appointmentType,
                                           @NotNull Instant scheduledAt, @Min(15) @Max(480) Integer durationMinutes,
                                           @Size(max = 512) String locationOrLink, @Size(max = 5000) String notes,
                                           Boolean allowOverlap) {
    }

    /** Absent fields stay unchanged. */
    public record UpdateAppointmentRequest(AppointmentStatus status, AppointmentType appointmentType,
                                           Instant scheduledAt, @Min(15) @Max(480) Integer durationMinutes,
                                           @Size(max = 512) String locationOrLink, @Size(max = 5000) String notes,
                                           Boolean allowOverlap) {
        boolean changesDetails() {
            return appointmentType != null || scheduledAt != null || durationMinutes != null
                    || locationOrLink != null || notes != null;
        }
    }

    public record AppointmentResponse(String id, String leadId, String caseId, String clientName, String clientPhone,
                                      String subject, AppointmentType appointmentType, AppointmentStatus status,
                                      Instant scheduledAt, int durationMinutes, List<UserSummary> attendees,
                                      String locationOrLink, String notes) {
        public static AppointmentResponse of(Appointment a) {
            Lead lead = a.client();
            return new AppointmentResponse(a.getId(), a.getLead() == null ? null : a.getLead().getId(),
                    a.getLegalCase() == null ? null : a.getLegalCase().getId(), lead.getFullName(), lead.getPhone(),
                    a.getLegalCase() == null ? lead.getReferenceCode() : a.getLegalCase().getTitle(),
                    a.getType(), a.getStatus(), a.getScheduledAt(), a.getDurationMinutes(),
                    a.attendees().stream().map(UserSummary::of).toList(), a.getLocationOrLink(), a.getNotes());
        }
    }
}
