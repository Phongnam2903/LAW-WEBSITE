package com.lawfirm.backend.auth;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.common.security.RateLimiter;
import com.lawfirm.backend.common.util.Hashes;
import com.lawfirm.backend.common.util.ReferenceCodes;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Optional second sign-in step with an authenticator app. */
@Service
@RequiredArgsConstructor
public class TwoFactorService {

    private static final Logger log = LoggerFactory.getLogger(TwoFactorService.class);
    private static final int RECOVERY_CODES = 10;
    private static final int MAX_WRONG_CODES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final String BAD_CODE = "Mã xác thực không đúng hoặc đã dùng";

    private final UserRepository users;
    private final RecoveryCodeRepository recoveryCodes;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;
    private final AuditService audit;
    private final AppProperties properties;
    private final SecureRandom random = new SecureRandom();

    public record Setup(String secret, String otpauthUri) {
    }

    /** Stores a secret that takes effect only once {@link #enable} has seen a code made with it. */
    @Transactional
    public Setup begin() {
        User user = current();
        if (user.isTwoFactorEnabled()) {
            throw BusinessRuleException.conflict("Xác thực 2 lớp đang bật");
        }
        String secret = Totp.newSecret();
        user.setTotpSecret(encrypt(secret));
        String label = URLEncoder.encode("Luật Nghiệp Hưng:" + user.getEmail(), StandardCharsets.UTF_8).replace("+", "%20");
        String issuer = URLEncoder.encode("Luật Nghiệp Hưng", StandardCharsets.UTF_8).replace("+", "%20");
        return new Setup(secret, "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + issuer);
    }

    /** Returns the recovery codes. Only their hashes are kept, so this is the one time they can be shown. */
    @Transactional
    public List<String> enable(String code) {
        User user = current();
        if (user.isTwoFactorEnabled() || user.getTotpSecret() == null) {
            throw BusinessRuleException.conflict("Hãy bắt đầu thiết lập lại");
        }
        rateLimiter.hit("2fa:" + user.getId(), MAX_WRONG_CODES, WINDOW);
        if (!acceptTotp(user, code)) {
            throw BusinessRuleException.badRequest(BAD_CODE);
        }
        user.setTotpEnabledAt(Instant.now());
        recoveryCodes.deleteByUserId(user.getId());
        List<String> codes = Stream.generate(() -> ReferenceCodes.random(12)).limit(RECOVERY_CODES).toList();
        codes.forEach(c -> recoveryCodes.save(new RecoveryCode(user.getId(), Hashes.sha256(c))));
        audit.record("ENABLE_2FA", "USER", user.getId(), null, null);
        return codes;
    }

    @Transactional
    public void disable(String password) {
        User user = current();
        rateLimiter.hit("2fa:" + user.getId(), MAX_WRONG_CODES, WINDOW);
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw BusinessRuleException.badRequest("Mật khẩu không đúng");
        }
        clear(user);
        audit.record("DISABLE_2FA", "USER", user.getId(), null, null);
    }

    @Transactional
    public void clear(User user) {
        user.setTotpSecret(null);
        user.setTotpEnabledAt(null);
        recoveryCodes.deleteByUserId(user.getId());
    }

    /** Checks the second step of a sign-in: an app code or an unused recovery code. */
    void requireCode(User user, String code) {
        if (!StringUtils.hasText(code)) {
            throw new BusinessRuleException(HttpStatus.UNAUTHORIZED, "two_factor_required", "Nhập mã xác thực 2 lớp");
        }
        // Counted per account, whatever address the guesses come from.
        rateLimiter.hit("2fa:" + user.getId(), MAX_WRONG_CODES, WINDOW);
        String typed = code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (!acceptTotp(user, typed) && recoveryCodes.use(user.getId(), Hashes.sha256(typed)) == 0) {
            audit.recordAs(null, "LOGIN_FAILED", "USER", user.getId(), null, null);
            throw new BusinessRuleException(HttpStatus.UNAUTHORIZED, "two_factor_invalid", BAD_CODE);
        }
        rateLimiter.reset("2fa:" + user.getId());
    }

    /** Each step is accepted once, so a code seen over someone's shoulder is of no use. */
    private boolean acceptTotp(User user, String code) {
        String secret = decrypt(user.getTotpSecret());
        long step = secret == null ? -1 : Totp.matchingStep(secret, code, Instant.now());
        return step > 0 && users.claimTotpStep(user.getId(), step) == 1;
    }

    private User current() {
        return users.findById(CurrentUser.require().id()).orElseThrow();
    }

    /** The key derives from JWT_SECRET. After that changes, users sign in with a recovery code and set 2FA up again. */
    private SecretKeySpec key() throws GeneralSecurityException {
        return new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(
                ("totp:" + properties.security().jwtSecret()).getBytes(StandardCharsets.UTF_8)), "AES");
    }

    private String encrypt(String text) {
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            byte[] sealed = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private String decrypt(String text) {
        try {
            byte[] bytes = Base64.getDecoder().decode(text);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, bytes, 0, 12));
            return new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            log.error("Không giải mã được khóa 2FA, có thể JWT_SECRET đã đổi", e);
            return null;
        }
    }
}
