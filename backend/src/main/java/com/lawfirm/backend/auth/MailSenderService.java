package com.lawfirm.backend.auth;

import com.lawfirm.backend.common.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Sends on another thread, so response time does not reveal whether an address has an account. */
@Service
@RequiredArgsConstructor
public class MailSenderService {

    private static final Logger log = LoggerFactory.getLogger(MailSenderService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppProperties properties;

    @Async
    public void send(String to, String subject, String text) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            if (properties.mail().logWhenUnconfigured()) {
                log.info("SMTP chưa cấu hình, nội dung mail gửi {}:\n{}\n{}", to, subject, text);
            } else {
                log.error("SMTP chưa cấu hình (MAIL_HOST): không gửi được mail \"{}\"", subject);
            }
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mail().from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            sender.send(message);
        } catch (MailException e) {
            log.error("Gửi mail \"{}\" thất bại", subject, e);
        }
    }
}
