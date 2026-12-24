package com.lawfirm.backend.portal;

import com.lawfirm.backend.auth.MailSenderService;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.RateLimiter;
import com.lawfirm.backend.common.util.Hashes;
import com.lawfirm.backend.common.util.SixDigitCode;
import com.lawfirm.backend.lead.LeadRepository;
import com.lawfirm.backend.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PortalAuthService {

    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private static final int MAX_ATTEMPTS = 5;
    private static final String BAD_CODE = "Mã đăng nhập không đúng hoặc đã hết hạn";

    private final PortalCodeRepository codes;
    private final PortalSessionRepository sessions;
    private final LeadRepository leads;
    private final MailSenderService mail;
    private final RateLimiter rateLimiter;
    private final AppProperties properties;
    private final SecureRandom random = new SecureRandom();

    /** Answers the same whether or not the firm knows the address. */
    @Transactional
    public void requestCode(String rawEmail, String ip) {
        String email = UserService.normalizeEmail(rawEmail);
        rateLimiter.hit("portal-ip:" + ip, 10, Duration.ofHours(1));
        rateLimiter.hit("portal-email:" + email, 3, Duration.ofMinutes(15));
        if (!leads.existsByEmailAndDeletedAtIsNull(email)) {
            return;
        }
        String code = SixDigitCode.next();
        codes.deleteByEmail(email);
        PortalCode stored = new PortalCode();
        stored.setEmail(email);
        stored.setCodeHash(hash(email, code));
        stored.setExpiresAt(Instant.now().plus(CODE_TTL));
        codes.save(stored);
        mail.send(email, "Mã đăng nhập cổng khách hàng - Luật Nghiệp Hưng",
                "Mã đăng nhập của Quý khách là " + code + ". Mã có hiệu lực trong 10 phút.\n"
                        + "Không chia sẻ mã này với bất kỳ ai, kể cả người tự xưng là nhân viên công ty.");
    }

    /** Returns the session token. Commits on failure too, so a wrong guess is counted. */
    @Transactional(noRollbackFor = BusinessRuleException.class)
    public String signIn(String rawEmail, String code) {
        String email = UserService.normalizeEmail(rawEmail);
        PortalCode stored = codes.lockByEmail(email).stream()
                .filter(c -> c.getExpiresAt().isAfter(Instant.now()) && c.getAttempts() < MAX_ATTEMPTS)
                .findFirst().orElseThrow(() -> BusinessRuleException.badRequest(BAD_CODE));
        if (!stored.getCodeHash().equals(hash(email, code))) {
            stored.setAttempts(stored.getAttempts() + 1);
            throw BusinessRuleException.badRequest(BAD_CODE);
        }
        codes.delete(stored);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.save(new PortalSession(email, Hashes.sha256(token),
                Instant.now().plus(properties.security().portalSessionTtl())));
        return token;
    }

    public Optional<String> emailOf(String token) {
        return sessions.findByTokenHash(Hashes.sha256(token))
                .filter(s -> s.getExpiresAt().isAfter(Instant.now())).map(PortalSession::getEmail);
    }

    @Transactional
    public void signOut(String token) {
        sessions.deleteByTokenHash(Hashes.sha256(token));
    }

    private String hash(String email, String code) {
        return SixDigitCode.hash(properties.security().jwtSecret(), "portal:" + email, code);
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purgeExpired() {
        codes.deleteExpired(Instant.now());
        sessions.deleteExpired(Instant.now());
    }
}
