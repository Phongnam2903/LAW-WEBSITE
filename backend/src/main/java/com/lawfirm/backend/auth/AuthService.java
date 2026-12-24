package com.lawfirm.backend.auth;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.common.security.RateLimiter;
import com.lawfirm.backend.common.util.Hashes;
import com.lawfirm.backend.common.util.SixDigitCode;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import com.lawfirm.backend.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration RESET_CODE_TTL = Duration.ofMinutes(10);
    private static final int MAX_RESET_ATTEMPTS = 5;
    private static final int MAX_FAILED_LOGINS = 5;
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final String BAD_CREDENTIALS = "Email hoặc mật khẩu không đúng";
    private static final String BAD_CODE = "Mã xác nhận không đúng hoặc đã hết hạn";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetCodeRepository resetCodes;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final MailSenderService mail;
    private final AuditService audit;
    private final RateLimiter rateLimiter;
    private final TwoFactorService twoFactor;
    private final AppProperties properties;
    private final SecureRandom random = new SecureRandom();

    public record Session(User user, String accessToken, String refreshToken) {
    }

    @Transactional(noRollbackFor = BusinessRuleException.class)
    public Session login(String rawEmail, String password, String code, String ip) {
        String email = UserService.normalizeEmail(rawEmail);
        String limitKey = "login:" + ip + ":" + email;
        rateLimiter.hit(limitKey, MAX_FAILED_LOGINS, LOGIN_WINDOW);

        User user = users.findByEmail(email).orElse(null);
        if (user == null) {
            // Spend the same time as a real check, so unknown addresses cannot be told apart.
            passwordEncoder.encode(password.length() > 72 ? "x" : password);
            throw BusinessRuleException.unauthorized(BAD_CREDENTIALS);
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash()) || !user.canSignIn()) {
            audit.recordAs(null, "LOGIN_FAILED", "USER", user.getId(), null, null);
            throw BusinessRuleException.unauthorized(BAD_CREDENTIALS);
        }
        rateLimiter.reset(limitKey);
        if (user.isTwoFactorEnabled()) {
            twoFactor.requireCode(user, code);
        }
        audit.recordAs(user.getId(), "LOGIN", "USER", user.getId(), null, null);
        return openSession(user);
    }

    /** Rotates the refresh token: each one works once. */
    @Transactional
    public Session refresh(String refreshToken) {
        String hash = Hashes.sha256(refreshToken);
        RefreshToken stored = refreshTokens.findByTokenHash(hash)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> BusinessRuleException.unauthorized("Phiên đăng nhập đã hết hạn"));
        User user = users.findById(stored.getUserId()).filter(User::canSignIn)
                .orElseThrow(() -> BusinessRuleException.unauthorized("Phiên đăng nhập đã hết hạn"));
        if (refreshTokens.deleteByTokenHash(hash) == 0) {
            throw BusinessRuleException.unauthorized("Phiên đăng nhập đã hết hạn");
        }
        return openSession(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.deleteByTokenHash(Hashes.sha256(refreshToken));
    }

    @Transactional
    public Session changePassword(String currentPassword, String newPassword) {
        User user = users.findById(CurrentUser.require().id()).orElseThrow();
        rateLimiter.hit("change-password:" + user.getId(), MAX_FAILED_LOGINS, LOGIN_WINDOW);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw BusinessRuleException.badRequest("Mật khẩu hiện tại không đúng");
        }
        setPassword(user, newPassword, "CHANGE_PASSWORD");
        return openSession(user);
    }

    /** Answers the same whether or not the address has an account. */
    @Transactional
    public void requestReset(String rawEmail, String ip) {
        String email = UserService.normalizeEmail(rawEmail);
        rateLimiter.hit("forgot-ip:" + ip, 10, Duration.ofHours(1));
        rateLimiter.hit("forgot-email:" + email, 3, Duration.ofMinutes(15));
        users.findByEmail(email).filter(User::canSignIn).ifPresent(user -> {
            String code = SixDigitCode.next();
            resetCodes.deleteByUserId(user.getId());
            PasswordResetCode reset = new PasswordResetCode();
            reset.setUserId(user.getId());
            reset.setCodeHash(hashCode(user, code));
            reset.setExpiresAt(Instant.now().plus(RESET_CODE_TTL));
            resetCodes.save(reset);
            mail.send(email, "Mã đặt lại mật khẩu - Luật Nghiệp Hưng",
                    "Mã xác nhận của bạn là " + code + ". Mã có hiệu lực trong 10 phút.\n"
                            + "Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.");
        });
    }

    /** Commits on failure too, so a wrong guess is counted. */
    @Transactional(noRollbackFor = BusinessRuleException.class)
    public void verifyResetCode(String email, String code) {
        checkCode(email, code);
    }

    @Transactional(noRollbackFor = BusinessRuleException.class)
    public void resetPassword(String email, String code, String newPassword) {
        PasswordResetCode reset = checkCode(email, code);
        reset.setUsedAt(Instant.now());
        setPassword(users.findById(reset.getUserId()).orElseThrow(), newPassword, "RESET_PASSWORD");
    }

    private PasswordResetCode checkCode(String rawEmail, String code) {
        User user = users.findByEmail(UserService.normalizeEmail(rawEmail)).filter(User::canSignIn)
                .orElseThrow(() -> BusinessRuleException.badRequest(BAD_CODE));
        PasswordResetCode reset = resetCodes.lockOpenCodes(user.getId()).stream()
                .filter(c -> c.getExpiresAt().isAfter(Instant.now()) && c.getAttempts() < MAX_RESET_ATTEMPTS)
                .findFirst().orElseThrow(() -> BusinessRuleException.badRequest(BAD_CODE));
        if (!reset.getCodeHash().equals(hashCode(user, code))) {
            reset.setAttempts(reset.getAttempts() + 1);
            throw BusinessRuleException.badRequest(BAD_CODE);
        }
        return reset;
    }

    private String hashCode(User user, String code) {
        return SixDigitCode.hash(properties.security().jwtSecret(), user.getId(), code);
    }

    private void setPassword(User user, String newPassword, String auditAction) {
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokens.deleteByUserId(user.getId());
        audit.recordAs(user.getId(), auditAction, "USER", user.getId(), null, null);
    }

    private Session openSession(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId())
                .issuedAt(now)
                .expiresAt(now.plus(properties.security().accessTokenTtl()))
                .build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(user.getId(), Hashes.sha256(refreshToken),
                now.plus(properties.security().refreshTokenTtl())));
        return new Session(user, accessToken, refreshToken);
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpiredTokens() {
        refreshTokens.deleteExpired(Instant.now());
    }
}
