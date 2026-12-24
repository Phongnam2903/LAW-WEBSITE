package com.lawfirm.backend.bootstrap;

import com.lawfirm.backend.cms.Blog;
import com.lawfirm.backend.cms.BlogRepository;
import com.lawfirm.backend.cms.CaseStudy;
import com.lawfirm.backend.cms.CaseStudyRepository;
import com.lawfirm.backend.cms.LegalService;
import com.lawfirm.backend.cms.LegalServiceRepository;
import com.lawfirm.backend.cms.ServiceCategory;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.util.Slugs;
import com.lawfirm.backend.lawyer.LawyerProfile;
import com.lawfirm.backend.lawyer.LawyerProfileRepository;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;

/**
 * Sample accounts and content for the local profile, so every screen has something to show.
 * All of it is labelled as sample data: none of it describes a real lawyer, client or matter.
 */
@Component
@Order(2)
@Profile("local")
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private static final String SAMPLE = "[Dữ liệu mẫu] ";

    private final AppProperties properties;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LawyerProfileRepository lawyers;
    private final LegalServiceRepository services;
    private final BlogRepository blogs;
    private final CaseStudyRepository caseStudies;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(properties.bootstrap().demoPassword()) || users.existsByEmail("lawyer@lawfirm.test")) {
            return;
        }
        User lawyer = user("lawyer@lawfirm.test", "Luật sư Mẫu", RoleName.LAWYER);
        user("assistant@lawfirm.test", "Trợ lý Mẫu", RoleName.LEGAL_ASSISTANT);
        User editor = user("content@lawfirm.test", "Biên tập Mẫu", RoleName.CONTENT_CREATOR);

        LawyerProfile profile = new LawyerProfile();
        profile.setUserId(lawyer.getId());
        profile.setName("Luật sư Mẫu");
        profile.setSlug("luat-su-mau");
        profile.setProfessionalTitle("Dữ liệu mẫu, không phải luật sư thật");
        profile.setPracticeAreas("Đất đai,Doanh nghiệp");
        profile.setBiography("Hồ sơ mẫu để xem trước giao diện. Hãy thay bằng thông tin thật trong trang quản trị.");
        profile.setExperience("Nội dung kinh nghiệm sẽ hiển thị ở đây.");
        profile.setQualifications("Nội dung bằng cấp và chứng chỉ hành nghề sẽ hiển thị ở đây.");
        profile.setPublished(true);
        lawyers.save(profile);

        service("Tranh chấp đất đai", ServiceCategory.PERSONAL, "Tư vấn và đại diện giải quyết tranh chấp quyền sử dụng đất.");
        service("Hôn nhân và gia đình", ServiceCategory.PERSONAL, "Ly hôn, quyền nuôi con, cấp dưỡng và chia tài sản chung.");
        service("Bào chữa hình sự", ServiceCategory.PERSONAL, "Hỗ trợ pháp lý cho bị can, bị cáo và người bị hại.");
        service("Tư vấn doanh nghiệp", ServiceCategory.CORPORATE, "Thành lập, thay đổi đăng ký và quản trị nội bộ doanh nghiệp.");
        service("Soạn thảo và rà soát hợp đồng", ServiceCategory.CORPORATE, "Kiểm soát rủi ro trong hợp đồng thương mại.");

        Blog blog = new Blog();
        blog.setTitle(SAMPLE + "Chuẩn bị gì trước buổi tư vấn đầu tiên?");
        blog.setSlug("chuan-bi-truoc-buoi-tu-van");
        blog.setSummary("Danh sách giấy tờ và thông tin nên có để buổi tư vấn hiệu quả hơn.");
        blog.setContent("""
                ## Giấy tờ nên mang theo

                - Giấy tờ tùy thân
                - Hợp đồng, biên bản và thư từ liên quan
                - Các quyết định hoặc thông báo đã nhận từ cơ quan nhà nước

                ## Thông tin nên ghi lại

                1. Diễn biến theo thứ tự thời gian
                2. Những người liên quan
                3. Kết quả bạn mong muốn

                *Bài viết mẫu, không thay thế ý kiến tư vấn của luật sư.*
                """);
        blog.setAuthor(editor);
        blog.setPublished(true);
        blog.setPublishedAt(Instant.now());
        blogs.save(blog);

        CaseStudy study = new CaseStudy();
        study.setTitle(SAMPLE + "Tranh chấp ranh giới đất giữa hai hộ liền kề");
        study.setSlug("mau-tranh-chap-ranh-gioi-dat");
        study.setBackground("Tình huống giả định để minh họa bố cục trang.");
        study.setChallenges("Hồ sơ địa chính qua các thời kỳ không thống nhất.");
        study.setLegalStrategy("Thu thập hồ sơ địa chính, đề nghị đo đạc lại và hòa giải tại cơ sở trước khi khởi kiện.");
        study.setOutcomes("Hai bên thống nhất ranh giới qua hòa giải (kết quả giả định).");
        study.setAuthor(lawyer);
        study.setPublished(true);
        study.setApprovedAt(Instant.now());
        caseStudies.save(study);
    }

    private User user(String email, String name, RoleName role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(name);
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode(properties.bootstrap().demoPassword()));
        return users.save(user);
    }

    private void service(String title, ServiceCategory category, String summary) {
        LegalService service = new LegalService();
        service.setTitle(title);
        service.setSlug(Slugs.slugify(title));
        service.setCategory(category);
        service.setSummary(summary);
        service.setDescription(summary + "\n\nNội dung chi tiết là dữ liệu mẫu, cần được công ty biên soạn và duyệt.");
        service.setPublished(true);
        services.save(service);
    }
}
