package com.lawfirm.backend;

import com.lawfirm.backend.user.RoleName;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTests extends ApiTestBase {

    @Test
    void refreshTokenIsHttpOnlyAndWorksOnce() throws Exception {
        Account user = account(RoleName.LAWYER);
        Cookie cookie = login(user.email(), PASSWORD).andReturn().getResponse().getCookie("refresh_token");
        assertThat(cookie.isHttpOnly()).isTrue();

        mvc.perform(MockMvcRequestBuilders.post("/auth/refresh").cookie(cookie)).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(user.email()))
                .andExpect(jsonPath("$.refreshToken").doesNotExist());
        mvc.perform(MockMvcRequestBuilders.post("/auth/refresh").cookie(cookie)).andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownAddressAndWrongPasswordLookTheSame() throws Exception {
        Account user = account(RoleName.LAWYER);
        String wrong = login(user.email(), "nope").andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknown = login("nobody@lawfirm.test", "nope").andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat((String) com.jayway.jsonpath.JsonPath.read(wrong, "$.message"))
                .isEqualTo(com.jayway.jsonpath.JsonPath.read(unknown, "$.message"));
    }

    @Test
    void repeatedFailuresFromOneAddressAreBlocked() throws Exception {
        Account user = account(RoleName.LAWYER);
        String body = "{\"email\":\"%s\",\"password\":\"wrong\"}".formatted(user.email());
        for (int i = 0; i < 6; i++) {
            mvc.perform(MockMvcRequestBuilders.post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)
                            .with(r -> { r.setRemoteAddr("192.0.2.7"); return r; }))
                    .andExpect(i < 5 ? status().isUnauthorized() : status().isTooManyRequests());
        }
    }

    @Test
    void lockingAnAccountStopsItsCurrentTokenAtOnce() throws Exception {
        Account admin = account(RoleName.SUPER_ADMIN);
        Account user = account(RoleName.LAWYER);
        get("/auth/me", user).andExpect(status().isOk());
        patch("/users/" + user.id(), admin, "{\"isActive\":false}").andExpect(status().isOk());
        get("/auth/me", user).andExpect(status().isUnauthorized());
        login(user.email(), PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetNeedsTheMailedCodeAndEndsOldSessions() throws Exception {
        Account user = account(RoleName.LAWYER);
        Cookie oldSession = login(user.email(), PASSWORD).andReturn().getResponse().getCookie("refresh_token");
        post("/auth/forgot-password", null, "{\"email\":\"%s\"}".formatted(user.email())).andExpect(status().isAccepted());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mail).send(eq(user.email()), any(), text.capture());
        String code = text.getValue().replaceAll("(?s)^\\D*(\\d{6}).*", "$1");
        String wrong = code.equals("000000") ? "000001" : "000000";

        String reset = "{\"email\":\"%s\",\"code\":\"%s\",\"newPassword\":\"Another12345\"}";
        post("/auth/reset-password", null, reset.formatted(user.email(), wrong)).andExpect(status().isBadRequest());
        post("/auth/reset-password", null, reset.formatted(user.email(), code)).andExpect(status().isNoContent());
        post("/auth/reset-password", null, reset.formatted(user.email(), code)).andExpect(status().isBadRequest());
        login(user.email(), "Another12345").andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.post("/auth/refresh").cookie(oldSession)).andExpect(status().isUnauthorized());
    }

    @Test
    void codeIsUselessAfterFiveWrongGuesses() throws Exception {
        Account user = account(RoleName.LAWYER);
        post("/auth/forgot-password", null, "{\"email\":\"%s\"}".formatted(user.email()));
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mail).send(eq(user.email()), any(), text.capture());
        String code = text.getValue().replaceAll("(?s)^\\D*(\\d{6}).*", "$1");
        String wrong = code.equals("000000") ? "000001" : "000000";
        String verify = "{\"email\":\"%s\",\"code\":\"%s\"}";
        for (int i = 0; i < 5; i++) {
            post("/auth/verify-reset-code", null, verify.formatted(user.email(), wrong)).andExpect(status().isBadRequest());
        }
        post("/auth/verify-reset-code", null, verify.formatted(user.email(), code)).andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordDoesNotRevealUnknownAddresses() throws Exception {
        String unknown = java.util.UUID.randomUUID() + "@lawfirm.test";
        post("/auth/forgot-password", null, "{\"email\":\"%s\"}".formatted(unknown)).andExpect(status().isAccepted());
        verify(mail, never()).send(eq(unknown), any(), any());
    }

    @Test
    void onlyAdministratorsManageUsersAndReadTheAuditLog() throws Exception {
        for (RoleName role : new RoleName[]{RoleName.LAWYER, RoleName.LEGAL_ASSISTANT, RoleName.CONTENT_CREATOR}) {
            Account user = account(role);
            get("/users", user).andExpect(status().isForbidden());
            get("/audit-logs", user).andExpect(status().isForbidden());
        }
        get("/users", null).andExpect(status().isUnauthorized());
        Account admin = account(RoleName.SUPER_ADMIN);
        get("/users", admin).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].passwordHash").doesNotExist());
        get("/audit-logs", admin).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].action").exists());
        send(HttpMethod.DELETE, "/audit-logs", admin, null).andExpect(status().is4xxClientError());
    }

    @Test
    void administratorCreatesAUserOnce() throws Exception {
        Account admin = account(RoleName.SUPER_ADMIN);
        String email = java.util.UUID.randomUUID() + "@lawfirm.test";
        String json = "{\"email\":\"%s\",\"fullName\":\"Mới\",\"roleId\":\"LAWYER\",\"password\":\"%s\"}";
        post("/users", admin, json.formatted(email, "short1")).andExpect(status().isBadRequest());
        post("/users", admin, json.formatted(email, PASSWORD)).andExpect(status().isCreated());
        post("/users", admin, json.formatted(email.toUpperCase(), PASSWORD)).andExpect(status().isConflict());
        login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void errorsAreInVietnamese() throws Exception {
        post("/users", account(RoleName.SUPER_ADMIN), """
                {"email":"a@lawfirm.test","password":"Matkhau12345","roleId":"LAWYER"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("fullName: không được để trống"));
        get("/users", account(RoleName.LAWYER)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thực hiện thao tác này"));
    }

    @Test
    void onlyTheWebsiteMayCallTheApiFromABrowser() throws Exception {
        for (String method : new String[]{"PUT", "PATCH", "DELETE"}) {
            mvc.perform(MockMvcRequestBuilders.options("/cms/blogs/x").header("Origin", "http://localhost:3000")
                            .header("Access-Control-Request-Method", method))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }
        mvc.perform(MockMvcRequestBuilders.options("/cms/blogs/x").header("Origin", "https://evil.test")
                .header("Access-Control-Request-Method", "PUT")).andExpect(status().isForbidden());
    }
}
