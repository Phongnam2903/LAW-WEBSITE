package com.lawfirm.backend.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/** Everything under {@code app.*}; the variables are listed in the root .env.example. */
@ConfigurationProperties("app")
public record AppProperties(@DefaultValue Security security, @DefaultValue Mail mail, @DefaultValue Bootstrap bootstrap) {

    public record Security(
            String jwtSecret,
            @DefaultValue("15m") Duration accessTokenTtl,
            @DefaultValue("7d") Duration refreshTokenTtl,
            @DefaultValue("true") boolean secureCookies,
            @DefaultValue("http://localhost:3000") List<String> allowedOrigins,
            @DefaultValue("") String recaptchaSecret,
            @DefaultValue("0.5") double recaptchaMinScore) {
    }

    /** With no SMTP host, {@code logWhenUnconfigured} prints mails to the console (local profile only). */
    public record Mail(@DefaultValue("no-reply@localhost") String from,
                       @DefaultValue("false") boolean logWhenUnconfigured) {
    }

    /** The first administrator, created only while no user exists. */
    public record Bootstrap(@DefaultValue("") String adminEmail, @DefaultValue("") String adminPassword,
                            @DefaultValue("") String demoPassword) {
    }
}
