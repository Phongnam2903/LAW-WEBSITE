package com.lawfirm.backend;

import com.lawfirm.backend.user.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ContentApiTests extends ApiTestBase {

    Account editor;
    String slug;

    @BeforeEach
    void editor() throws Exception {
        editor = account(RoleName.CONTENT_CREATOR);
        slug = "bai-" + UUID.randomUUID();
    }

    @Test
    void blogIsPublicOnlyWhilePublished() throws Exception {
        String json = "{\"title\":\"Bài viết\",\"slug\":\"%s\",\"content\":\"Nội dung\",\"isPublished\":%s}";
        String id = read(post("/cms/blogs", editor, json.formatted(slug, false)).andExpect(status().isCreated()), "$.id");
        get("/blogs/" + slug, null).andExpect(status().isNotFound());
        get("/blogs?size=100", null).andExpect(jsonPath("$.items[*].slug").value(not(hasItem(slug))));

        send(HttpMethod.PUT, "/cms/blogs/" + id, editor, json.formatted(slug, true)).andExpect(status().isOk());
        patch("/seo", editor, "{\"targetType\":\"BLOG\",\"targetId\":\"%s\",\"metaTitle\":\"Tiêu đề SEO\"}".formatted(id)).andExpect(status().isOk());
        get("/blogs/" + slug, null).andExpect(status().isOk()).andExpect(jsonPath("$.content").value("Nội dung"))
                .andExpect(jsonPath("$.seo.metaTitle").value("Tiêu đề SEO"));
        post("/cms/blogs", editor, json.formatted(slug, true)).andExpect(status().isConflict());

        send(HttpMethod.DELETE, "/cms/blogs/" + id, editor, null).andExpect(status().isNoContent());
        get("/blogs/" + slug, null).andExpect(status().isNotFound());
    }

    @Test
    void servicesAreFilteredByCategoryAndSlugIsGenerated() throws Exception {
        String title = "Đất đai " + UUID.randomUUID();
        String created = read(post("/cms/services", editor, """
                {"title":"%s","category":"CORPORATE","description":"Mô tả","isPublished":true}""".formatted(title))
                .andExpect(status().isCreated()), "$.slug");
        org.assertj.core.api.Assertions.assertThat(created).startsWith("dat-dai-");
        get("/services?category=CORPORATE", null).andExpect(jsonPath("$[*].slug").value(hasItem(created)));
        get("/services?category=PERSONAL", null).andExpect(jsonPath("$[*].slug").value(not(hasItem(created))));
        post("/cms/services", account(RoleName.LAWYER), """
                {"title":"x","category":"PERSONAL","description":"y","isPublished":true}""").andExpect(status().isForbidden());
    }

    @Test
    void caseStudyNeedsAnAdministratorAndEveryEditWithdrawsIt() throws Exception {
        Account author = account(RoleName.LAWYER);
        Account admin = account(RoleName.SUPER_ADMIN);
        String json = """
                {"title":"Vụ mẫu","slug":"%s","background":"a","challenges":"b","legalStrategy":"c","outcomes":"d"}""".formatted(slug);
        String path = "/cms/case-studies/" + read(post("/cms/case-studies", author, json).andExpect(status().isCreated()), "$.id");
        String publish = "{\"isPublished\":true,\"anonymizationConfirmed\":true}";
        get(path, account(RoleName.LAWYER)).andExpect(status().isNotFound());
        patch(path + "/publication", editor, publish).andExpect(status().isForbidden());
        patch(path + "/publication", admin, "{\"isPublished\":true}").andExpect(status().isBadRequest());
        get("/case-studies/" + slug, null).andExpect(status().isNotFound());
        patch(path + "/publication", admin, publish).andExpect(status().isOk());
        get("/case-studies/" + slug, null).andExpect(status().isOk());
        send(HttpMethod.PUT, path, author, json).andExpect(status().isOk());
        get("/case-studies/" + slug, null).andExpect(status().isNotFound());
    }

    @Test
    void lawyerProfileHidesTheAccountBehindIt() throws Exception {
        Account lawyer = account(RoleName.LAWYER);
        String json = """
                {"userId":"%s","name":"Nguyễn Văn Thử","professionalTitle":"%s","experience":"5 năm",
                 "practiceAreas":["Đất đai","Hình sự"],"isPublished":true}""";
        post("/cms/lawyers", editor, json.formatted(lawyer.id(), "")).andExpect(status().isBadRequest());
        post("/cms/lawyers", editor, json.formatted(editor.id(), "Luật sư")).andExpect(status().is4xxClientError());
        String profileSlug = read(post("/cms/lawyers", editor, json.formatted(lawyer.id(), "Luật sư")).andExpect(status().isCreated()), "$.slug");
        post("/cms/lawyers", editor, json.formatted(lawyer.id(), "Luật sư")).andExpect(status().isConflict());
        get("/lawyers/" + profileSlug, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.practiceAreas[1]").value("Hình sự"))
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    @Test
    void imagesAreCheckedAndServedPublicly() throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3, 4, 5};
        when(storage.get(startsWith("media/"))).thenReturn(png);
        mvc.perform(multipart("/media").file(new MockMultipartFile("file", "a.svg", "image/svg+xml", "<svg/>".getBytes()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())).andExpect(status().isBadRequest());
        String id = read(mvc.perform(multipart("/media").file(new MockMultipartFile("file", "a.png", "image/png", png))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())).andExpect(status().isCreated()), "$.id");
        get("/media/" + id, null).andExpect(status().isOk()).andExpect(content().contentType("image/png")).andExpect(content().bytes(png));
    }
}
