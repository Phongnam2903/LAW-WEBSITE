package com.lawfirm.backend;

import com.lawfirm.backend.user.RoleName;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** What clients can and cannot reach through the portal. */
class PortalApiTests extends ApiTestBase {

    private static final byte[] PDF = "%PDF-1.7 test".getBytes();

    Account assistant;
    Account lawyer;
    String email;
    String caseId;

    @BeforeEach
    void clientWithCase() throws Exception {
        assistant = account(RoleName.LEGAL_ASSISTANT);
        lawyer = account(RoleName.LAWYER);
        email = UUID.randomUUID() + "@example.test";
        caseId = newCaseFor(email);
    }

    @Test
    void theCaseStaysHiddenUntilStaffReleaseIt() throws Exception {
        Cookie session = signIn(email);
        portal(HttpMethod.GET, "/overview", session, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.requests", hasSize(1))).andExpect(jsonPath("$.cases", hasSize(0)));
        portal(HttpMethod.GET, "/cases/" + caseId, session, null).andExpect(status().isNotFound());
        release();
        portal(HttpMethod.GET, "/overview", session, null).andExpect(jsonPath("$.cases", hasSize(1)));
        portal(HttpMethod.GET, "/cases/" + caseId, session, null).andExpect(status().isOk());
    }

    @Test
    void anotherClientSeesNothingOfIt() throws Exception {
        release();
        String otherEmail = UUID.randomUUID() + "@example.test";
        newCaseFor(otherEmail);
        Cookie other = signIn(otherEmail);
        portal(HttpMethod.GET, "/cases/" + caseId, other, null).andExpect(status().isNotFound());
        portal(HttpMethod.POST, "/cases/" + caseId + "/messages", other, "{\"content\":\"x\"}").andExpect(status().isNotFound());
        String doc = upload(caseId, "noi-bo.pdf");
        portal(HttpMethod.GET, "/cases/" + caseId + "/documents/" + doc + "/download", other, null).andExpect(status().isNotFound());
    }

    @Test
    void portalAndStaffSessionsDoNotMix() throws Exception {
        release();
        Cookie session = signIn(email);
        mvc.perform(MockMvcRequestBuilders.get("/portal/overview")).andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.get("/portal/overview").header(HttpHeaders.AUTHORIZATION, "Bearer " + assistant.token()))
                .andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.get("/cases/" + caseId).cookie(session)).andExpect(status().isUnauthorized());
        portal(HttpMethod.POST, "/auth/sign-out", session, null).andExpect(status().isNoContent());
        portal(HttpMethod.GET, "/overview", session, null).andExpect(status().isUnauthorized());
    }

    @Test
    void codesAreSingleUseLimitedAndSilentAboutUnknownAddresses() throws Exception {
        String unknown = UUID.randomUUID() + "@example.test";
        requestCode(unknown);
        verify(mail, never()).send(eq(unknown), any(), any());

        String code = requestCode(email);
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            signIn(email, wrong).andExpect(status().isBadRequest());
        }
        signIn(email, code).andExpect(status().isBadRequest());

        String fresh = requestCode(email);
        signIn(email, fresh).andExpect(status().isNoContent());
        signIn(email, fresh).andExpect(status().isBadRequest());
    }

    @Test
    void clientSeesOnlyWhatStaffShare() throws Exception {
        release();
        String secret = upload(caseId, "noi-bo.pdf");
        String shared = upload(caseId, "don-khoi-kien.pdf");
        patch("/documents/" + shared, lawyer, "{\"clientVisible\":true}").andExpect(status().isOk());
        post("/cases/" + caseId + "/activities", lawyer, "{\"type\":\"NOTE\",\"details\":\"Ghi chú mật\"}");
        String due = Instant.now().plus(5, ChronoUnit.DAYS).toString();
        String task = "{\"kind\":\"HEARING\",\"title\":\"%s\",\"dueAt\":\"" + due + "\",\"clientVisible\":%s}";
        post("/cases/" + caseId + "/tasks", lawyer, task.formatted("Phiên hòa giải", true)).andExpect(status().isCreated());
        post("/cases/" + caseId + "/tasks", lawyer, task.formatted("Chuẩn bị luận cứ", false)).andExpect(status().isCreated());
        when(storage.presignedDownloadUrl(any(), eq("don-khoi-kien.pdf"), any())).thenReturn(URI.create("http://storage.test/x").toURL());

        Cookie session = signIn(email);
        portal(HttpMethod.GET, "/cases/" + caseId, session, null)
                .andExpect(jsonPath("$.documents", hasSize(1))).andExpect(jsonPath("$.documents[0].id").value(shared))
                .andExpect(jsonPath("$.milestones", hasSize(1))).andExpect(jsonPath("$.milestones[0].title").value("Phiên hòa giải"))
                .andExpect(content().string(not(containsString("Ghi chú mật"))))
                .andExpect(content().string(not(containsString(lawyer.email()))));
        portal(HttpMethod.GET, "/cases/" + caseId + "/documents/" + shared + "/download", session, null).andExpect(status().isOk());
        portal(HttpMethod.GET, "/cases/" + caseId + "/documents/" + secret + "/download", session, null).andExpect(status().isNotFound());
    }

    @Test
    void messagesAndFilesGoBothWays() throws Exception {
        post("/cases/" + caseId + "/messages", lawyer, "{\"content\":\"Chào anh\"}").andExpect(status().isConflict());
        release();
        Cookie session = signIn(email);
        portal(HttpMethod.POST, "/cases/" + caseId + "/messages", session, "{\"content\":\"Khi nào ra tòa?\"}").andExpect(status().isCreated());
        get("/notifications", lawyer).andExpect(jsonPath("$.items[0].type").value("CLIENT_MESSAGE"));
        post("/cases/" + caseId + "/messages", lawyer, "{\"content\":\"Tuần sau ạ\"}").andExpect(status().isCreated());
        get("/cases/" + caseId + "/messages", lawyer).andExpect(jsonPath("$", hasSize(2)));
        verify(mail).send(eq(email), contains("Tin nhắn mới"), any());

        mvc.perform(multipart("/portal/cases/" + caseId + "/documents").file(new MockMultipartFile("file", "cccd.pdf", "application/pdf", PDF))
                .cookie(session)).andExpect(status().isCreated());
        get("/documents?caseId=" + caseId, lawyer).andExpect(jsonPath("$[0].originalName").value("cccd.pdf"));

        patch("/cases/" + caseId, lawyer, "{\"status\":\"CLOSED\"}").andExpect(status().isOk());
        portal(HttpMethod.POST, "/cases/" + caseId + "/messages", session, "{\"content\":\"x\"}").andExpect(status().isConflict());
        portal(HttpMethod.GET, "/cases/" + caseId, session, null).andExpect(status().isOk());
    }

    @Test
    void correctingTheEmailMovesAccess() throws Exception {
        release();
        Cookie old = signIn(email);
        String leadId = read(get("/cases/" + caseId, assistant), "$.lead.id");
        String corrected = UUID.randomUUID() + "@example.test";
        patch("/leads/" + leadId, assistant, "{\"email\":\"%s\"}".formatted(corrected)).andExpect(status().isOk());
        portal(HttpMethod.GET, "/cases/" + caseId, old, null).andExpect(status().isNotFound());
        portal(HttpMethod.GET, "/cases/" + caseId, signIn(corrected), null).andExpect(status().isNotFound());
        release();
        portal(HttpMethod.GET, "/cases/" + caseId, signIn(corrected), null).andExpect(status().isOk());
    }

    private String newCaseFor(String clientEmail) throws Exception {
        String code = read(post("/leads", null, LEAD.replace("guest@example.test", clientEmail)), "$.referenceCode");
        String lead = read(get("/leads?q=" + code, assistant), "$.items[0].id");
        patch("/leads/" + lead, assistant, "{\"status\":\"CONTACTED\"}");
        patch("/leads/" + lead, assistant, "{\"status\":\"QUALIFIED\"}");
        return read(post("/cases", assistant, "{\"leadId\":\"%s\",\"lawyerIds\":[\"%s\"]}".formatted(lead, lawyer.id()))
                .andExpect(status().isCreated()), "$.id");
    }

    private void release() throws Exception {
        patch("/cases/" + caseId, assistant, "{\"portalEnabled\":true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.portalEnabled").value(true));
    }

    private String upload(String id, String name) throws Exception {
        return read(mvc.perform(multipart("/documents").file(new MockMultipartFile("file", name, "application/pdf", PDF))
                .param("caseId", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + lawyer.token())), "$.id");
    }

    private String requestCode(String address) throws Exception {
        post("/portal/auth/request-code", null, "{\"email\":\"%s\"}".formatted(address)).andExpect(status().isAccepted());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mail, org.mockito.Mockito.atLeast(0)).send(eq(address), contains("Mã đăng nhập"), text.capture());
        if (text.getAllValues().isEmpty()) {
            return null;
        }
        Matcher matcher = Pattern.compile("\\d{6}").matcher(text.getValue());
        return matcher.find() ? matcher.group() : null;
    }

    private ResultActions signIn(String address, String code) throws Exception {
        return post("/portal/auth/sign-in", null, "{\"email\":\"%s\",\"code\":\"%s\"}".formatted(address, code));
    }

    private Cookie signIn(String address) throws Exception {
        Cookie cookie = signIn(address, requestCode(address)).andExpect(status().isNoContent()).andReturn().getResponse()
                .getCookie("portal_session");
        assert cookie != null && cookie.isHttpOnly();
        verify(mail, atLeastOnce()).send(eq(address), any(), any());
        return cookie;
    }

    private ResultActions portal(HttpMethod method, String path, Cookie session, String json) throws Exception {
        var request = MockMvcRequestBuilders.request(method, "/portal" + path).cookie(session);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
}
