package com.lawfirm.backend.lead;

import com.lawfirm.backend.appointment.AppointmentType;
import com.lawfirm.backend.user.UserDtos.UserSummary;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class LeadDtos {

    private static final String PHONE = "^[0-9+\\s\\-().]{9,20}$";

    private LeadDtos() {
    }

    /**
     * The public consultation form. {@code website} is a honeypot: people never see the field, so
     * any value in it means a bot.
     */
    public record PublicLeadRequest(
            @NotBlank(message = "Vui lòng nhập họ tên") @Size(max = 255) String fullName,
            @NotBlank(message = "Vui lòng nhập số điện thoại")
            @Pattern(regexp = PHONE, message = "Số điện thoại không hợp lệ") String phone,
            @Email(message = "Email không hợp lệ") @Size(max = 255) String email,
            @NotBlank(message = "Vui lòng mô tả vụ việc")
            @Size(min = 15, max = 5000, message = "Mô tả cần 15-5000 ký tự") String issueDescription,
            @Size(max = 50) String practiceArea,
            AppointmentType preferredType,
            LeadUrgency urgency,
            @Size(max = 100) String preferredTime,
            @NotNull(message = "Bạn cần đồng ý chính sách bảo mật")
            @AssertTrue(message = "Bạn cần đồng ý chính sách bảo mật") Boolean consent,
            String website,
            String captchaToken) {
    }

    /** All a guest gets back: nothing about staff or internal ids. */
    public record LeadReceipt(String referenceCode) {
    }

    public record InternalLeadRequest(
            @NotBlank @Size(max = 255) String fullName,
            @Pattern(regexp = PHONE, message = "Số điện thoại không hợp lệ") String phone,
            @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 5000) String issueDescription,
            @Size(max = 50) String practiceArea,
            @NotNull LeadSource source,
            LeadUrgency urgency) {
    }

    /**
     * Absent fields stay unchanged; an empty {@code assignedTo} removes the assignment. Changing the
     * email closes the client portal of the lead's case until staff open it again.
     */
    public record UpdateLeadRequest(LeadStatus status, @Size(max = 500) String lostReason, String assignedTo,
                                    @Size(min = 1, max = 255) String fullName,
                                    @Pattern(regexp = PHONE, message = "Số điện thoại không hợp lệ") String phone,
                                    @Email(message = "Email không hợp lệ") @Size(max = 255) String email) {
    }

    public record NoteRequest(@NotBlank @Size(max = 5000) String content) {
    }

    public record LeadResponse(String id, String referenceCode, String fullName, String email, String phone,
                               String issueDescription, String practiceArea, AppointmentType preferredType,
                               LeadUrgency urgency, String preferredTime, LeadSource source, LeadStatus status,
                               String lostReason, Instant consentAt, UserSummary assignedTo, Instant createdAt,
                               Instant updatedAt) {
        public static LeadResponse of(Lead l) {
            return new LeadResponse(l.getId(), l.getReferenceCode(), l.getFullName(), l.getEmail(), l.getPhone(),
                    l.getIssueDescription(), l.getPracticeArea(), l.getPreferredType(), l.getUrgency(),
                    l.getPreferredTime(), l.getSource(), l.getStatus(), l.getLostReason(), l.getConsentAt(),
                    UserSummary.of(l.getAssignedTo()), l.getCreatedAt(), l.getUpdatedAt());
        }
    }

    public record NoteResponse(String id, UserSummary author, String content, Instant createdAt) {
        static NoteResponse of(LeadNote n) {
            return new NoteResponse(n.getId(), UserSummary.of(n.getAuthor()), n.getContent(), n.getCreatedAt());
        }
    }

    public record DuplicateHint(String id, String referenceCode, LeadStatus status, Instant createdAt) {
    }

    public record LeadDetail(LeadResponse lead, String caseId, List<NoteResponse> notes,
                             List<DuplicateHint> possibleDuplicates) {
    }
}
