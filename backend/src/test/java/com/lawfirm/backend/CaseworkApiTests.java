package com.lawfirm.backend;

import com.lawfirm.backend.user.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Lead, case, appointment, document and notification flows, with who may see what. */
class CaseworkApiTests extends ApiTestBase {

    private static final byte[] PDF = "%PDF-1.7 test".getBytes();

    Account assistant;
    Account lawyer;
    Account otherLawyer;

    @BeforeEach
    void staff() throws Exception {
        assistant = account(RoleName.LEGAL_ASSISTANT);
        lawyer = account(RoleName.LAWYER);
        otherLawyer = account(RoleName.LAWYER);
    }

    @Test
    void publicFormStoresTheLeadAndNotifiesTheOffice() throws Exception {
        String id = newLead(assistant);
        get("/leads/" + id, assistant).andExpect(status().isOk())
                .andExpect(jsonPath("$.lead.status").value("NEW"))
                .andExpect(jsonPath("$.lead.source").value("WEBSITE"))
                .andExpect(jsonPath("$.lead.consentAt").isNotEmpty());
        get("/notifications", assistant).andExpect(jsonPath("$.items[*].link").value(hasItem("/admin/leads/" + id)));
        get("/notifications", lawyer).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void publicFormRejectsBadInputAndIgnoresBots() throws Exception {
        post("/leads", null, LEAD.replace("true", "false")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.referenceCode").doesNotExist());
        post("/leads", null, LEAD.replace("0912345678", "abc")).andExpect(status().isBadRequest());
        post("/leads", null, LEAD.replace("\"consent\"", "\"website\":\"http://spam.test\",\"consent\""))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.referenceCode").value("NH-000000"));
        get("/leads?q=NH-000000", assistant).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void lawyersSeeOnlyTheirLeads() throws Exception {
        String id = newLead(assistant);
        get("/leads/" + id, lawyer).andExpect(status().isNotFound());
        patch("/leads/" + id, assistant, "{\"assignedTo\":\"%s\"}".formatted(lawyer.id())).andExpect(status().isOk());
        get("/leads/" + id, lawyer).andExpect(status().isOk());
        get("/leads", lawyer).andExpect(jsonPath("$.items", hasSize(1)));
        get("/leads/" + id, otherLawyer).andExpect(status().isNotFound());
        get("/leads", otherLawyer).andExpect(jsonPath("$.items", hasSize(0)));
        get("/leads", account(RoleName.CONTENT_CREATOR)).andExpect(status().isForbidden());
        get("/leads", null).andExpect(status().isUnauthorized());
    }

    @Test
    void leadStatusFollowsTheWorkflow() throws Exception {
        String id = newLead(assistant);
        patch("/leads/" + id, assistant, "{\"status\":\"QUALIFIED\"}").andExpect(status().isConflict());
        patch("/leads/" + id, assistant, "{\"status\":\"CONVERTED\"}").andExpect(status().isConflict());
        patch("/leads/" + id, assistant, "{\"status\":\"LOST\"}").andExpect(status().isBadRequest());
        patch("/leads/" + id, assistant, "{\"status\":\"LOST\",\"lostReason\":\"Không liên lạc được\"}").andExpect(status().isOk());
        patch("/leads/" + id, assistant, "{\"status\":\"CONTACTED\"}").andExpect(status().isConflict());
    }

    @Test
    void qualifiedLeadBecomesExactlyOneCase() throws Exception {
        String raw = newLead(assistant);
        post("/cases", assistant, "{\"leadId\":\"%s\"}".formatted(raw)).andExpect(status().isConflict());

        String lead = newQualifiedLead(assistant);
        String request = "{\"leadId\":\"%s\",\"lawyerIds\":[\"%s\"]}".formatted(lead, lawyer.id());
        String caseId = read(post("/cases", assistant, request).andExpect(status().isCreated()), "$.id");
        post("/cases", assistant, request).andExpect(status().isConflict());
        get("/leads/" + lead, assistant).andExpect(jsonPath("$.lead.status").value("CONVERTED"))
                .andExpect(jsonPath("$.caseId").value(caseId));

        get("/cases/" + caseId, lawyer).andExpect(status().isOk());
        get("/cases/" + caseId, otherLawyer).andExpect(status().isNotFound());
        get("/cases", otherLawyer).andExpect(jsonPath("$.items", hasSize(0)));
        get("/notifications", lawyer).andExpect(jsonPath("$.items[0].link").value("/admin/cases/" + caseId));
        get("/dashboard", lawyer).andExpect(status().isOk()).andExpect(jsonPath("$.casesByStatus.OPEN").value(1));
        get("/dashboard", otherLawyer).andExpect(jsonPath("$.casesByStatus.OPEN").doesNotExist());
    }

    @Test
    void lawyerWorksTheCaseButCannotReassignOrReopenIt() throws Exception {
        String caseId = newCase();
        String path = "/cases/" + caseId;
        patch(path, lawyer, "{\"status\":\"ON_HOLD\"}").andExpect(status().isConflict());
        patch(path, lawyer, "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        patch(path, lawyer, "{\"lawyerIds\":[\"%s\"]}".formatted(otherLawyer.id())).andExpect(status().isForbidden());
        post(path + "/activities", lawyer, "{\"type\":\"HEARING\",\"details\":\"Phiên hòa giải\"}").andExpect(status().isCreated());
        post(path + "/activities", lawyer, "{\"type\":\"STATUS_CHANGE\",\"details\":\"x\"}").andExpect(status().isBadRequest());
        patch(path, lawyer, "{\"status\":\"CLOSED\"}").andExpect(status().isOk()).andExpect(jsonPath("$.closedAt").isNotEmpty());
        post(path + "/activities", lawyer, "{\"type\":\"NOTE\",\"details\":\"x\"}").andExpect(status().isConflict());
        patch(path, lawyer, "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isForbidden());
        patch(path, account(RoleName.SUPER_ADMIN), "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        get(path, lawyer).andExpect(jsonPath("$.activities[*].type").value(hasItem("HEARING")));
    }

    @Test
    void appointmentsFollowTheirLeadOrCase() throws Exception {
        String caseId = newCase();
        Instant when = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        String json = "{\"caseId\":\"%s\",\"appointmentType\":\"ONLINE\",\"scheduledAt\":\"%s\"}";
        post("/appointments", lawyer, json.formatted(caseId, Instant.now().minusSeconds(60))).andExpect(status().isBadRequest());
        post("/appointments", otherLawyer, json.formatted(caseId, when)).andExpect(status().isNotFound());
        post("/appointments", assistant, "{\"appointmentType\":\"ONLINE\",\"scheduledAt\":\"%s\"}".formatted(when))
                .andExpect(status().isBadRequest());
        ResultActions created = post("/appointments", assistant, json.formatted(caseId, when)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.scheduledAt").value(when.toString()));
        String path = "/appointments/" + read(created, "$.id");

        get("/appointments", lawyer).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].scheduledAt").value(when.toString()));
        get("/appointments", otherLawyer).andExpect(jsonPath("$.items", hasSize(0)));
        get("/dashboard", lawyer).andExpect(jsonPath("$.upcomingAppointments", hasSize(1)));
        patch(path, otherLawyer, "{\"status\":\"CONFIRMED\"}").andExpect(status().isNotFound());
        patch(path, lawyer, "{\"status\":\"COMPLETED\"}").andExpect(status().isConflict());
        patch(path, lawyer, "{\"status\":\"CONFIRMED\"}").andExpect(status().isOk());
        patch(path, lawyer, "{\"status\":\"CANCELED\"}").andExpect(status().isOk());
        patch(path, lawyer, "{\"scheduledAt\":\"%s\"}".formatted(when.plusSeconds(3600))).andExpect(status().isConflict());
    }

    @Test
    void documentsAreCheckedScopedAndSoftDeleted() throws Exception {
        String caseId = newCase();
        when(storage.presignedDownloadUrl(anyString(), eq("hop-dong.pdf"), any())).thenReturn(URI.create("http://storage.test/x").toURL());

        upload(lawyer, caseId, "virus.exe", PDF).andExpect(status().isBadRequest());
        upload(lawyer, caseId, "gia-mao.pdf", "MZ not a pdf".getBytes()).andExpect(status().isBadRequest());
        upload(otherLawyer, caseId, "hop-dong.pdf", PDF).andExpect(status().isNotFound());
        verify(storage, never()).put(any(), any(), anyLong(), any());

        String id = read(upload(lawyer, caseId, "hop-dong.pdf", PDF).andExpect(status().isCreated()), "$.id");
        verify(storage).put(startsWith("cases/" + caseId + "/"), any(), eq((long) PDF.length), eq("application/pdf"));
        get("/documents/" + id + "/download", lawyer).andExpect(jsonPath("$.url").value("http://storage.test/x"));
        get("/documents/" + id + "/download", otherLawyer).andExpect(status().isNotFound());
        send(HttpMethod.DELETE, "/documents/" + id, lawyer, null).andExpect(status().isForbidden());
        send(HttpMethod.DELETE, "/documents/" + id, assistant, null).andExpect(status().isNoContent());
        get("/documents?caseId=" + caseId, lawyer).andExpect(jsonPath("$", hasSize(0)));
        get("/documents/" + id + "/download", lawyer).andExpect(status().isNotFound());
        verify(storage, never()).delete(any());
    }

    @Test
    void guestAttachmentFollowsTheLeadIntoTheCase() throws Exception {
        String code = read(mvc.perform(multipart("/leads")
                .file(new MockMultipartFile("lead", "", "application/json", LEAD.getBytes("UTF-8")))
                .file(new MockMultipartFile("file", "C:\\tai-lieu\\so-do.pdf", "application/pdf", PDF))
                .with(r -> { r.setRemoteAddr(randomIp()); return r; })).andExpect(status().isCreated()), "$.referenceCode");
        String lead = read(get("/leads?q=" + code, assistant), "$.items[0].id");
        get("/documents?leadId=" + lead, assistant).andExpect(jsonPath("$[0].originalName").value("so-do.pdf"));
        patch("/leads/" + lead, assistant, "{\"status\":\"CONTACTED\"}");
        patch("/leads/" + lead, assistant, "{\"status\":\"QUALIFIED\"}");
        String caseId = read(post("/cases", assistant,
                "{\"leadId\":\"%s\",\"lawyerIds\":[\"%s\"]}".formatted(lead, lawyer.id())), "$.id");
        get("/documents?caseId=" + caseId, lawyer).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void notificationsBelongToTheirReader() throws Exception {
        newLead(assistant);
        String id = read(get("/notifications", assistant), "$.items[0].id");
        String before = get("/notifications/unread-count", assistant).andReturn().getResponse().getContentAsString();
        post("/notifications/" + id + "/read", lawyer, null).andExpect(status().isNoContent());
        get("/notifications/unread-count", assistant).andExpect(content().json(before));
        post("/notifications/" + id + "/read", assistant, null).andExpect(status().isNoContent());
        get("/notifications?size=100", assistant)
                .andExpect(jsonPath("$.items[?(@.id=='" + id + "')].isRead").value(hasItem(true)));
    }

    private String newCase() throws Exception {
        return read(post("/cases", assistant, "{\"leadId\":\"%s\",\"lawyerIds\":[\"%s\"]}"
                .formatted(newQualifiedLead(assistant), lawyer.id())).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions upload(Account as, String caseId, String name, byte[] content) throws Exception {
        return mvc.perform(multipart("/documents").file(new MockMultipartFile("file", name, "application/pdf", content))
                .param("caseId", caseId).header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token()));
    }
}
