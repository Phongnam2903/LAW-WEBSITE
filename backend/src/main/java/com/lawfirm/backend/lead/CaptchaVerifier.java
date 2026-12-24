package com.lawfirm.backend.lead;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

/** reCAPTCHA v3 check, active only when RECAPTCHA_SECRET is set. */
@Component
public class CaptchaVerifier {

    private static final Logger log = LoggerFactory.getLogger(CaptchaVerifier.class);
    private static final String VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";

    private final AppProperties.Security config;
    private final RestClient http;

    public CaptchaVerifier(AppProperties properties) {
        this.config = properties.security();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().requestFactory(factory).build();
        if (!StringUtils.hasText(config.recaptchaSecret())) {
            log.warn("RECAPTCHA_SECRET chưa được đặt: form tư vấn chỉ được bảo vệ bằng honeypot và giới hạn tần suất");
        }
    }

    public void verify(String token) {
        if (!StringUtils.hasText(config.recaptchaSecret())) {
            return;
        }
        if (!StringUtils.hasText(token) || !accepted(token)) {
            throw BusinessRuleException.badRequest("Không xác minh được yêu cầu. Vui lòng thử lại hoặc gọi hotline.");
        }
    }

    private boolean accepted(String token) {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", config.recaptchaSecret());
        form.add("response", token);
        try {
            Map<?, ?> body = http.post().uri(VERIFY_URL).body(form).retrieve().body(Map.class);
            return body != null && Boolean.TRUE.equals(body.get("success"))
                    && body.get("score") instanceof Number score && score.doubleValue() >= config.recaptchaMinScore();
        } catch (RestClientException e) {
            log.error("Không gọi được dịch vụ reCAPTCHA", e);
            return false;
        }
    }
}
