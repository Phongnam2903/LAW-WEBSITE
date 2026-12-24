package com.lawfirm.backend.auth;

import com.lawfirm.backend.auth.AuthDtos.ChangePasswordRequest;
import com.lawfirm.backend.auth.AuthDtos.DisableTwoFactorRequest;
import com.lawfirm.backend.auth.AuthDtos.EnableTwoFactorRequest;
import com.lawfirm.backend.auth.AuthDtos.ForgotPasswordRequest;
import com.lawfirm.backend.auth.AuthDtos.LoginRequest;
import com.lawfirm.backend.auth.AuthDtos.RecoveryCodesResponse;
import com.lawfirm.backend.auth.AuthDtos.ResetPasswordRequest;
import com.lawfirm.backend.auth.AuthDtos.TokenResponse;
import com.lawfirm.backend.auth.AuthDtos.VerifyCodeRequest;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.user.UserDtos.UserResponse;
import com.lawfirm.backend.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService service;
    private final UserService users;
    private final TwoFactorService twoFactor;
    private final AppProperties properties;

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return withSession(service.login(request.email(), request.password(), request.code(),
                http.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String token) {
        if (token == null) {
            throw BusinessRuleException.unauthorized("Chưa đăng nhập");
        }
        return withSession(service.refresh(token));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String token) {
        if (token != null) {
            service.logout(token);
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    @GetMapping("/me")
    public UserResponse me() {
        return UserResponse.of(users.get(CurrentUser.require().id()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<TokenResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return withSession(service.changePassword(request.currentPassword(), request.newPassword()));
    }

    @PostMapping("/2fa/setup")
    public ResponseEntity<TwoFactorService.Setup> setUpTwoFactor() {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(twoFactor.begin());
    }

    @PostMapping("/2fa/enable")
    public ResponseEntity<RecoveryCodesResponse> enableTwoFactor(@Valid @RequestBody EnableTwoFactorRequest request) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new RecoveryCodesResponse(twoFactor.enable(request.code())));
    }

    @PostMapping("/2fa/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableTwoFactor(@Valid @RequestBody DisableTwoFactorRequest request) {
        twoFactor.disable(request.password());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        service.requestReset(request.email(), http.getRemoteAddr());
    }

    @PostMapping("/verify-reset-code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyResetCode(@Valid @RequestBody VerifyCodeRequest request) {
        service.verifyResetCode(request.email(), request.code());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        service.resetPassword(request.email(), request.code(), request.newPassword());
    }

    private ResponseEntity<TokenResponse> withSession(AuthService.Session session) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), properties.security().refreshTokenTtl()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new TokenResponse(session.accessToken(), properties.security().accessTokenTtl().toSeconds(),
                        UserResponse.of(session.user())));
    }

    /** SameSite=Strict is what lets CSRF protection stay off: no other site can make a browser send this cookie. */
    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true).secure(properties.security().secureCookies()).sameSite("Strict")
                .path("/api/v1/auth").maxAge(maxAge).build().toString();
    }
}
