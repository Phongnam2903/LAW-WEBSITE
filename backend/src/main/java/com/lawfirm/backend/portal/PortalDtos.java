package com.lawfirm.backend.portal;

import com.lawfirm.backend.appointment.Appointment;
import com.lawfirm.backend.appointment.AppointmentStatus;
import com.lawfirm.backend.appointment.AppointmentType;
import com.lawfirm.backend.cases.CaseMessage;
import com.lawfirm.backend.cases.CaseStatus;
import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.document.Document;
import com.lawfirm.backend.invoice.InvoiceDtos.InvoiceResponse;
import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.lead.LeadStatus;
import com.lawfirm.backend.task.CaseTask;

import java.time.Instant;
import java.util.List;

/** What a client may see: no internal notes, activities, staff emails or other clients. */
public final class PortalDtos {

    private PortalDtos() {
    }

    public record PortalRequest(String referenceCode, LeadStatus status, String practiceArea, Instant createdAt) {
        static PortalRequest of(Lead l) {
            return new PortalRequest(l.getReferenceCode(), l.getStatus(), l.getPracticeArea(), l.getCreatedAt());
        }
    }

    public record PortalCaseSummary(String id, String title, CaseStatus status, String referenceCode, Instant openedAt) {
        static PortalCaseSummary of(LegalCase c) {
            return new PortalCaseSummary(c.getId(), c.getTitle(), c.getStatus(), c.getLead().getReferenceCode(), c.getOpenedAt());
        }
    }

    public record PortalOverview(String email, List<PortalRequest> requests, List<PortalCaseSummary> cases) {
    }

    public record PortalAppointment(AppointmentType appointmentType, AppointmentStatus status, Instant scheduledAt,
                                    int durationMinutes, String locationOrLink) {
        static PortalAppointment of(Appointment a) {
            return new PortalAppointment(a.getType(), a.getStatus(), a.getScheduledAt(), a.getDurationMinutes(), a.getLocationOrLink());
        }
    }

    public record PortalMilestone(CaseTask.Kind kind, String title, Instant dueAt, boolean completed) {
        static PortalMilestone of(CaseTask t) {
            return new PortalMilestone(t.getKind(), t.getTitle(), t.getDueAt(), t.getCompletedAt() != null);
        }
    }

    public record PortalDocument(String id, String originalName, long sizeBytes, boolean fromClient, Instant uploadedAt) {
        static PortalDocument of(Document d) {
            return new PortalDocument(d.getId(), d.getOriginalName(), d.getSizeBytes(), d.getUploadedBy() == null, d.getCreatedAt());
        }
    }

    /** {@code authorName} is null for the client's own messages. */
    public record PortalMessage(String id, String authorName, String content, Instant createdAt) {
        static PortalMessage of(CaseMessage m) {
            return new PortalMessage(m.getId(), m.getAuthor() == null ? null : m.getAuthor().getFullName(),
                    m.getContent(), m.getCreatedAt());
        }
    }

    public record PortalCase(PortalCaseSummary summary, List<String> lawyers, Instant closedAt,
                             List<PortalAppointment> appointments, List<PortalMilestone> milestones,
                             List<PortalDocument> documents, List<PortalMessage> messages,
                             List<InvoiceResponse> invoices) {
    }
}
