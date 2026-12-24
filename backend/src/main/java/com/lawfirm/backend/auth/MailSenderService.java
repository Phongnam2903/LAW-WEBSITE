package com.lawfirm.backend.auth;

import com.lawfirm.backend.common.config.AppProperties;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Sends on another thread, so response time does not reveal whether an address has an account. */
@Service
@RequiredArgsConstructor
public class MailSenderService {

    private static final Logger log = LoggerFactory.getLogger(MailSenderService.class);
    private static final int ATTEMPTS = 3;

    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppProperties properties;

    @Async
    public void send(String to, String subject, String text) {
        deliver(to, subject, text, null);
    }

    /** {@code calendar} is an iCalendar document, attached so the reader can add the meeting. */
    @Async
    public void sendWithCalendar(String to, String subject, String text, String calendar) {
        deliver(to, subject, text, calendar);
    }

    private void deliver(String to, String subject, String text, String calendar) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            if (properties.mail().logWhenUnconfigured()) {
                log.info("SMTP chưa cấu hình, nội dung mail gửi {}:\n{}\n{}", to, subject, text);
            } else {
                log.error("SMTP chưa cấu hình (MAIL_HOST): không gửi được mail \"{}\"", subject);
            }
            return;
        }
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                MimeMessage message = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, calendar != null, StandardCharsets.UTF_8.name());
                helper.setFrom(properties.mail().from());
                helper.setTo(to);
                // A guest's name may be part of the subject: a line break in it would add headers.
                helper.setSubject(subject.replaceAll("\\p{Cntrl}+", " "));
                helper.setText(text);
                if (calendar != null) {
                    helper.addAttachment("lich-hen.ics",
                            new ByteArrayResource(calendar.getBytes(StandardCharsets.UTF_8)), "text/calendar; charset=UTF-8");
                }
                sender.send(message);
                return;
            } catch (MailException | jakarta.mail.MessagingException e) {
                log.error("Gửi mail \"{}\" thất bại (lần {}/{})", subject, attempt, ATTEMPTS, e);
            }
            try {
                Thread.sleep(Duration.ofSeconds(10L * attempt).toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
