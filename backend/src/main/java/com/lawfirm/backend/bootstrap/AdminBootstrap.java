package com.lawfirm.backend.bootstrap;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserDtos;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;

/** Creates the first administrator from the environment, only while the users table is empty. */
@Component
@Order(1)
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String email = properties.bootstrap().adminEmail();
        String password = properties.bootstrap().adminPassword();
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("Chưa có tài khoản nào. Đặt BOOTSTRAP_ADMIN_EMAIL và BOOTSTRAP_ADMIN_PASSWORD rồi khởi động lại.");
            return;
        }
        if (!password.matches(UserDtos.PASSWORD_REGEX)) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD không đạt yêu cầu: " + UserDtos.PASSWORD_MESSAGE);
        }
        User admin = new User();
        admin.setEmail(email.trim().toLowerCase(Locale.ROOT));
        admin.setFullName("Quản trị viên");
        admin.setRole(RoleName.SUPER_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        users.save(admin);
        log.info("Đã tạo tài khoản quản trị đầu tiên");
    }
}
