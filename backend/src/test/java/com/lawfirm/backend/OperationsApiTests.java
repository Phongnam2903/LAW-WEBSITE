package com.lawfirm.backend;

import com.lawfirm.backend.appointment.AppointmentReminder;
import com.lawfirm.backend.auth.TotpCodes;
import com.lawfirm.backend.task.TaskReminder;
import com.lawfirm.backend.user.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Deadlines, reminders, invoices, reports, two-factor sign-in, data erasure and AI feedback. */
class OperationsApiTests extends ApiTestBase {

    @Autowired
    AppointmentReminder appointmentReminder;
    @Autowired
    TaskReminder taskReminder;
    @Autowired
    JdbcTemplate jdbc;

    Account assistant;
    Account lawyer;
    Account otherLawyer;
    Account admin;
    String email;
    String caseId;

    @BeforeEach
    void setUp() throws Exception {
        assistant = account(RoleName.LEGAL_ASSISTANT);
        lawyer = account(RoleName.LAWYER);
        otherLawyer = account(RoleName.LAWYER);
        admin = account(RoleName.SUPER_ADMIN);
        email = UUID.randomUUID() + "@example.test";
        String lead = newQualifiedLead(assistant);
        patch("/leads/" + lead, assistant, "{\"email\":\"%s\"}".formatted(email)).andExpect(status().isOk());
        caseId = read(post("/cases", assistant, "{\"leadId\":\"%s\",\"lawyerIds\":[\"%s\"]}".formatted(lead, lawyer.id())), "$.id");
    }

    @Test
    void overlappingAppointmentsNeedAnExplicitYes() throws Exception {
        Instant when = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        String json = "{\"caseId\":\"" + caseId + "\",\"appointmentType\":\"OFFLINE\",\"scheduledAt\":\"%s\",\"durationMinutes\":60%s}";
        String first = read(post("/appointments", lawyer, json.formatted(when, "")).andExpect(status().isCreated()), "$.id");
        post("/appointments", lawyer, json.formatted(when.plusSeconds(1800), "")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("schedule_conflict"));
        post("/appointments", lawyer, json.formatted(when.minusSeconds(1800), "")).andExpect(status().isConflict());
        String next = read(post("/appointments", lawyer, json.formatted(when.plusSeconds(3600), "")).andExpect(status().isCreated()), "$.id");
        patch("/appointments/" + next, lawyer, "{\"scheduledAt\":\"%s\"}".formatted(when.plusSeconds(60))).andExpect(status().isConflict());
        patch("/appointments/" + first, lawyer, "{\"notes\":\"Mang bản gốc\"}").andExpect(status().isOk());
        post("/appointments", lawyer, json.formatted(when.plusSeconds(1800), ",\"allowOverlap\":true")).andExpect(status().isCreated());
        patch("/appointments/" + first, lawyer, "{\"status\":\"CANCELED\"}").andExpect(status().isOk());
    }

    @Test
    void clientHearsOnlyAboutConfirmedAppointmentsAndIsRemindedOnce() throws Exception {
        Instant when = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        String id = read(post("/appointments", assistant, "{\"caseId\":\"%s\",\"appointmentType\":\"ONLINE\",\"scheduledAt\":\"%s\"}"
                .formatted(caseId, when)), "$.id");
        verify(mail, never()).sendWithCalendar(eq(email), any(), any(), any());
        patch("/appointments/" + id, assistant, "{\"status\":\"CONFIRMED\"}").andExpect(status().isOk());
        verify(mail).sendWithCalendar(eq(email), contains("Xác nhận lịch hẹn"), any(), contains("BEGIN:VEVENT"));

        appointmentReminder.remindUpcoming();
        verify(mail, never()).sendWithCalendar(eq(email), contains("Nhắc lịch hẹn"), any(), any());
        jdbc.update("update appointments set scheduled_at = ? where id = ?", Timestamp.from(Instant.now().plus(20, ChronoUnit.HOURS)), id);
        appointmentReminder.remindUpcoming();
        appointmentReminder.remindUpcoming();
        verify(mail, times(1)).sendWithCalendar(eq(email), contains("Nhắc lịch hẹn"), any(), any());

        patch("/appointments/" + id, assistant, "{\"status\":\"CANCELED\"}").andExpect(status().isOk());
        verify(mail).sendWithCalendar(eq(email), contains("Hủy lịch hẹn"), any(), contains("STATUS:CANCELLED"));
    }

    @Test
    void tasksFollowTheCaseAndRemindTheirAssignee() throws Exception {
        String due = Instant.now().plus(10, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
        String json = "{\"kind\":\"DEADLINE\",\"title\":\"Nộp đơn kháng cáo\",\"dueAt\":\"" + due + "\",\"assignedTo\":\"%s\"}";
        post("/cases/" + caseId + "/tasks", otherLawyer, json.formatted(otherLawyer.id())).andExpect(status().isNotFound());
        post("/cases/" + caseId + "/tasks", assistant, json.formatted(otherLawyer.id())).andExpect(status().isBadRequest());
        String id = read(post("/cases/" + caseId + "/tasks", assistant, json.formatted(lawyer.id())).andExpect(status().isCreated()), "$.id");
        get("/tasks?mine=true&open=true", lawyer).andExpect(jsonPath("$.items", hasSize(1)));
        get("/tasks", otherLawyer).andExpect(jsonPath("$.items", hasSize(0)));
        patch("/tasks/" + id, otherLawyer, "{\"completed\":true}").andExpect(status().isNotFound());

        taskReminder.remind();
        assertReminders(lawyer, 0);
        due(id, Duration.TWO_DAYS);
        taskReminder.remind();
        taskReminder.remind();
        assertReminders(lawyer, 1);
        due(id, Duration.TWO_HOURS);
        taskReminder.remind();
        assertReminders(lawyer, 2);
        due(id, Duration.PAST);
        taskReminder.remind();
        taskReminder.remind();
        assertReminders(lawyer, 3);

        patch("/tasks/" + id, lawyer, "{\"completed\":true}").andExpect(status().isOk()).andExpect(jsonPath("$.completedAt").isNotEmpty());
        get("/tasks?open=true", lawyer).andExpect(jsonPath("$.items", hasSize(0)));
        send(HttpMethod.DELETE, "/tasks/" + id, lawyer, null).andExpect(status().isNoContent());
    }

    private enum Duration {
        TWO_DAYS(48), TWO_HOURS(2), PAST(-1);

        private final int hours;

        Duration(int hours) {
            this.hours = hours;
        }
    }

    private void due(String taskId, Duration in) {
        jdbc.update("update case_tasks set due_at = ? where id = ?", Timestamp.from(Instant.now().plus(in.hours, ChronoUnit.HOURS)), taskId);
    }

    private void assertReminders(Account who, int count) throws Exception {
        get("/notifications?size=100", who).andExpect(jsonPath("$.items[?(@.type=='TASK_REMINDER')]", hasSize(count)));
    }

    @Test
    void invoicesFollowTheirWorkflow() throws Exception {
        String path = "/cases/" + caseId + "/invoices";
        String json = "{\"description\":\"Phí tư vấn đợt 1\",\"amount\":5000000,\"dueDate\":\"2030-01-31\"}";
        post(path, lawyer, json).andExpect(status().isForbidden());
        post(path, assistant, json.replace("5000000", "-1")).andExpect(status().isBadRequest());
        String id = read(post(path, assistant, json).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.payment").isEmpty()), "$.id");
        patch("/invoices/" + id, assistant, "{\"status\":\"PAID\"}").andExpect(status().isConflict());
        patch("/invoices/" + id, assistant, "{\"amount\":6000000}").andExpect(status().isOk());
        patch("/invoices/" + id, assistant, "{\"status\":\"SENT\"}").andExpect(status().isOk());
        verify(mail).send(eq(email), contains("Phiếu thu phí dịch vụ"), contains("6.000.000 đồng"));
        patch("/invoices/" + id, assistant, "{\"amount\":1000000}").andExpect(status().isConflict());
        get("/invoices", lawyer).andExpect(jsonPath("$.items", hasSize(1)));
        get("/invoices", otherLawyer).andExpect(jsonPath("$.items", hasSize(0)));
        patch("/invoices/" + id, assistant, "{\"status\":\"PAID\"}").andExpect(status().isOk()).andExpect(jsonPath("$.paidAt").isNotEmpty());
        patch("/invoices/" + id, assistant, "{\"status\":\"VOID\"}").andExpect(status().isConflict());
        String today = LocalDate.now().toString();
        get("/reports/summary?from=" + LocalDate.now().minusDays(1) + "&to=" + LocalDate.now().plusDays(1), assistant)
                .andExpect(status().isOk()).andExpect(jsonPath("$.paidAmount").value(greaterThanOrEqualTo(6000000)))
                .andExpect(jsonPath("$.casesOpened").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.leadsOverTime['" + today + "']").exists());
        get("/reports/summary?from=2026-01-01&to=2026-12-31", lawyer).andExpect(status().isForbidden());
        get("/reports/summary?from=2026-02-01&to=2026-01-01", assistant).andExpect(status().isBadRequest());
    }

    @Test
    void exportNeutralizesFormulas() throws Exception {
        post("/leads", null, LEAD.replace("Khách Kiểm Thử", "=HYPERLINK(1)")).andExpect(status().isCreated());
        String day = LocalDate.now().toString();
        ResultActions csv = get("/reports/leads.csv?from=" + LocalDate.now().minusDays(1) + "&to=" + LocalDate.now().plusDays(1), assistant)
                .andExpect(status().isOk());
        csv.andExpect(content().string(containsString("\"'=HYPERLINK(1)\""))).andExpect(content().string(not(containsString("\"=HYPERLINK"))));
        get("/reports/leads.csv?from=" + day + "&to=" + day, lawyer).andExpect(status().isForbidden());
    }

    @Test
    void twoFactorSignIn() throws Exception {
        String secret = read(post("/auth/2fa/setup", lawyer, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.otpauthUri").value(containsString("secret="))), "$.secret");
        login(lawyer.email(), PASSWORD).andExpect(status().isOk());
        post("/auth/2fa/enable", lawyer, "{\"code\":\"000000\"}").andExpect(status().isBadRequest());
        String recovery = read(post("/auth/2fa/enable", lawyer, "{\"code\":\"%s\"}".formatted(TotpCodes.now(secret, 0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recoveryCodes", hasSize(10))), "$.recoveryCodes[0]");
        get("/auth/me", lawyer).andExpect(jsonPath("$.twoFactorEnabled").value(true));

        login(lawyer.email(), PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("two_factor_required"));
        login(lawyer.email(), "Sai-mat-khau-1").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("unauthorized"));
        String code = TotpCodes.now(secret, 1);
        loginWith(code).andExpect(status().isOk());
        loginWith(code).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("two_factor_invalid"));
        loginWith(recovery.toLowerCase()).andExpect(status().isOk());
        loginWith(recovery).andExpect(status().isUnauthorized());

        post("/auth/2fa/disable", lawyer, "{\"password\":\"sai\"}").andExpect(status().isBadRequest());
        patch("/users/" + lawyer.id(), admin, "{\"resetTwoFactor\":true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFactorEnabled").value(false));
        login(lawyer.email(), PASSWORD).andExpect(status().isOk());
    }

    private ResultActions loginWith(String code) throws Exception {
        return post("/auth/login", null, "{\"email\":\"%s\",\"password\":\"%s\",\"code\":\"%s\"}".formatted(lawyer.email(), PASSWORD, code));
    }

    @Test
    void erasingALeadRemovesThePersonButNotTheCaseworkRecords() throws Exception {
        String lead = newLead(assistant);
        post("/leads/" + lead + "/notes", assistant, "{\"content\":\"Khách bận buổi sáng\"}");
        send(HttpMethod.DELETE, "/leads/" + lead + "/personal-data", assistant, null).andExpect(status().isForbidden());
        send(HttpMethod.DELETE, "/leads/" + lead + "/personal-data", admin, null).andExpect(status().isNoContent());
        get("/leads/" + lead, assistant).andExpect(jsonPath("$.lead.phone").isEmpty()).andExpect(jsonPath("$.lead.email").isEmpty())
                .andExpect(jsonPath("$.lead.issueDescription").isEmpty()).andExpect(jsonPath("$.notes", hasSize(0)))
                .andExpect(content().string(not(containsString("Khách Kiểm Thử"))));
        get("/notifications?size=100", assistant).andExpect(jsonPath("$.items[*].link").value(not(hasItem("/admin/leads/" + lead))));

        String converted = read(get("/cases/" + caseId, assistant), "$.lead.id");
        send(HttpMethod.DELETE, "/leads/" + converted + "/personal-data", admin, null).andExpect(status().isConflict());
    }

    @Test
    void feedbackOnTheAssistantReachesStaff() throws Exception {
        String question = "Hỏi " + UUID.randomUUID();
        post("/chat-feedback", null, "{\"helpful\":false,\"question\":\"%s\",\"answer\":\"Trả lời\"}".formatted(question)).andExpect(status().isCreated());
        String id = read(get("/chat-feedback?helpful=false&reviewed=false", lawyer).andExpect(jsonPath("$.items[*].question").value(hasItem(question))), "$.items[0].id");
        patch("/chat-feedback/" + id, lawyer, "{\"reviewed\":true}").andExpect(status().isOk());
        get("/chat-feedback", account(RoleName.CONTENT_CREATOR)).andExpect(status().isForbidden());
        get("/chat-feedback", null).andExpect(status().isUnauthorized());
    }

    @Test
    void searchFindsPublishedContentOnlyAndIgnoresAccents() throws Exception {
        Account editor = account(RoleName.CONTENT_CREATOR);
        String word = "Zx" + UUID.randomUUID().toString().substring(0, 8);
        String json = "{\"title\":\"%s Thừa kế\",\"content\":\"Nội dung\",\"isPublished\":%s}";
        post("/cms/blogs", editor, json.formatted(word, true)).andExpect(status().isCreated());
        post("/cms/blogs", editor, json.formatted(word + " nháp", false)).andExpect(status().isCreated());
        get("/search?q=" + word.toLowerCase() + " thua ke", null).andExpect(status().isOk()).andExpect(jsonPath("$.blogs", hasSize(1)));
        get("/search?q=a", null).andExpect(status().isBadRequest());
    }
}
