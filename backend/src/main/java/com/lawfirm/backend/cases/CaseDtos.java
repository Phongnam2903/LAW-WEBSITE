package com.lawfirm.backend.cases;

import com.lawfirm.backend.lead.LeadDtos.LeadResponse;
import com.lawfirm.backend.user.UserDtos.UserSummary;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public final class CaseDtos {

    private CaseDtos() {
    }

    /** Opens a case from a QUALIFIED lead. Without lawyers, the lead's own lawyer (if any) takes it. */
    public record ConvertLeadRequest(@NotBlank String leadId, @Size(max = 255) String title,
                                     @Size(max = 10000) String description, Set<String> lawyerIds) {
    }

    /** Absent fields stay unchanged; {@code lawyerIds} replaces the whole assignment. */
    public record UpdateCaseRequest(@Size(min = 1, max = 255) String title, @Size(max = 10000) String description,
                                    CaseStatus status, Set<String> lawyerIds, Boolean portalEnabled) {
    }

    public record ActivityRequest(@NotNull CaseActivity.Type type, @NotBlank @Size(max = 10000) String details) {
    }

    public record MessageRequest(@NotBlank @Size(max = 5000) String content) {
    }

    /** {@code author} is null for the client's own messages. */
    public record MessageResponse(String id, UserSummary author, String content, Instant createdAt) {
        public static MessageResponse of(CaseMessage m) {
            return new MessageResponse(m.getId(), UserSummary.of(m.getAuthor()), m.getContent(), m.getCreatedAt());
        }
    }

    public record CaseResponse(String id, String title, String description, CaseStatus status, String clientName,
                               String referenceCode, List<UserSummary> lawyers, Instant openedAt, Instant closedAt,
                               Instant updatedAt, boolean portalEnabled) {
        static CaseResponse of(LegalCase c) {
            return new CaseResponse(c.getId(), c.getTitle(), c.getDescription(), c.getStatus(),
                    c.getLead().getFullName(), c.getLead().getReferenceCode(),
                    c.getLawyers().stream().map(UserSummary::of).sorted(Comparator.comparing(UserSummary::fullName)).toList(),
                    c.getOpenedAt(), c.getClosedAt(), c.getUpdatedAt(), c.isPortalEnabled());
        }
    }

    public record ActivityResponse(String id, CaseActivity.Type type, String details, UserSummary author,
                                   Instant createdAt) {
        static ActivityResponse of(CaseActivity a) {
            return new ActivityResponse(a.getId(), a.getType(), a.getDetails(), UserSummary.of(a.getAuthor()), a.getCreatedAt());
        }
    }

    public record CaseDetail(CaseResponse legalCase, LeadResponse lead, List<ActivityResponse> activities) {
    }
}
