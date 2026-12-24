package com.lawfirm.backend;

import com.jayway.jsonpath.JsonPath;
import com.lawfirm.backend.auth.MailSenderService;
import com.lawfirm.backend.storage.StorageService;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the real application on the lawfirm_test database; only storage and mail are replaced. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestBase {

    static final String PASSWORD = "Testing12345";

    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository users;
    @Autowired
    PasswordEncoder passwordEncoder;
    @MockitoBean
    StorageService storage;
    @MockitoBean
    MailSenderService mail;

    /** Each account is new, so tests do not depend on each other or on earlier runs. */
    record Account(String id, String email, String token) {
    }

    Account account(RoleName role) throws Exception {
        User user = new User();
        user.setEmail(UUID.randomUUID() + "@lawfirm.test");
        user.setFullName("Test " + role);
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        users.save(user);
        String body = login(user.getEmail(), PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return new Account(user.getId(), user.getEmail(), JsonPath.read(body, "$.accessToken"));
    }

    ResultActions login(String email, String password) throws Exception {
        return send(HttpMethod.POST, "/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    ResultActions send(HttpMethod method, String path, Account as, String json) throws Exception {
        var request = MockMvcRequestBuilders.request(method, path).with(r -> {
            r.setRemoteAddr(randomIp());
            return r;
        });
        if (as != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + as.token());
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    ResultActions get(String path, Account as) throws Exception {
        return send(HttpMethod.GET, path, as, null);
    }

    ResultActions post(String path, Account as, String json) throws Exception {
        return send(HttpMethod.POST, path, as, json);
    }

    ResultActions patch(String path, Account as, String json) throws Exception {
        return send(HttpMethod.PATCH, path, as, json);
    }

    static String read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
    }

    static String randomIp() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return "10." + r.nextInt(256) + "." + r.nextInt(256) + "." + r.nextInt(256);
    }

    static final String LEAD = """
            {"fullName":"Khách Kiểm Thử","phone":"0912345678","email":"guest@example.test",
             "issueDescription":"Tranh chấp ranh giới đất với hộ liền kề","practiceArea":"LAND",
             "preferredType":"ONLINE","urgency":"HIGH","consent":true}""";

    /** Submits the public form and returns the new lead's id. */
    String newLead(Account staff) throws Exception {
        String code = read(post("/leads", null, LEAD).andExpect(status().isCreated()), "$.referenceCode");
        return read(get("/leads?q=" + code, staff).andExpect(status().isOk()), "$.items[0].id");
    }

    String newQualifiedLead(Account staff) throws Exception {
        String id = newLead(staff);
        patch("/leads/" + id, staff, "{\"status\":\"CONTACTED\"}").andExpect(status().isOk());
        patch("/leads/" + id, staff, "{\"status\":\"QUALIFIED\"}").andExpect(status().isOk());
        return id;
    }
}
