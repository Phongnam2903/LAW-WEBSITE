package com.lawfirm.backend.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/** Everything under {@code app.*}; the variables are listed in the root .env.example. */
@ConfigurationProperties("app")
public record AppProperties(@DefaultValue("http://localhost:3000") String siteUrl, @DefaultValue Security security,
                            @DefaultValue Mail mail, @DefaultValue Bootstrap bootstrap,
                            @DefaultValue Antivirus antivirus, @DefaultValue Payment payment) {

    public record Security(
            String jwtSecret,
            @DefaultValue("15m") Duration accessTokenTtl,
            @DefaultValue("7d") Duration refreshTokenTtl,
            @DefaultValue("12h") Duration portalSessionTtl,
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

    /** The clamd service that scans uploads. With no host, files are accepted unscanned. */
    public record Antivirus(@DefaultValue("") String host, @DefaultValue("3310") int port) {
    }

    /** The account shown on invoices. Until all of it is set, invoices carry no transfer code. */
    public record Payment(@DefaultValue("") String bankBin, @DefaultValue("") String bankName,
                          @DefaultValue("") String accountNumber, @DefaultValue("") String accountName) {

        public boolean isConfigured() {
            return !bankBin.isBlank() && !accountNumber.isBlank() && !accountName.isBlank();
        }
    }
}
