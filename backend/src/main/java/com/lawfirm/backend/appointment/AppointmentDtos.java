package com.lawfirm.backend.appointment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class AppointmentDtos {

    private AppointmentDtos() {
    }

    public record CreateAppointmentRequest(String leadId, String caseId, @NotNull AppointmentType appointmentType,
                                           @NotNull Instant scheduledAt, @Size(max = 512) String locationOrLink,
                                           @Size(max = 5000) String notes) {
    }

    /** Absent fields stay unchanged. */
    public record UpdateAppointmentRequest(AppointmentStatus status, AppointmentType appointmentType,
                                           Instant scheduledAt, @Size(max = 512) String locationOrLink,
                                           @Size(max = 5000) String notes) {
        boolean changesDetails() {
            return appointmentType != null || scheduledAt != null || locationOrLink != null || notes != null;
        }
    }

    public record AppointmentResponse(String id, String leadId, String caseId, String clientName, String clientPhone,
                                      String subject, AppointmentType appointmentType, AppointmentStatus status,
                                      Instant scheduledAt, String locationOrLink, String notes) {
        public static AppointmentResponse of(Appointment a) {
            var lead = a.getLead() != null ? a.getLead() : a.getLegalCase().getLead();
            return new AppointmentResponse(a.getId(), a.getLead() == null ? null : a.getLead().getId(),
                    a.getLegalCase() == null ? null : a.getLegalCase().getId(), lead.getFullName(), lead.getPhone(),
                    a.getLegalCase() == null ? lead.getReferenceCode() : a.getLegalCase().getTitle(),
                    a.getType(), a.getStatus(), a.getScheduledAt(), a.getLocationOrLink(), a.getNotes());
        }
    }
}
