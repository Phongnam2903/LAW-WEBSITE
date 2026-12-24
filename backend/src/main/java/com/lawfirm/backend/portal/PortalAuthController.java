package com.lawfirm.backend.portal;

import com.lawfirm.backend.common.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/portal/auth")
@RequiredArgsConstructor
public class PortalAuthController {

    public record CodeRequest(@NotBlank @Email String email) {
    }

    public record SignInRequest(@NotBlank @Email String email, @NotNull @Pattern(regexp = "\\d{6}") String code) {
    }

    private final PortalAuthService service;
    private final AppProperties properties;

    @PostMapping("/request-code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestCode(@Valid @RequestBody CodeRequest request, HttpServletRequest http) {
        service.requestCode(request.email(), http.getRemoteAddr());
    }

    @PostMapping("/sign-in")
    public ResponseEntity<Void> signIn(@Valid @RequestBody SignInRequest request) {
        return withCookie(service.signIn(request.email(), request.code()), properties.security().portalSessionTtl());
    }

    @PostMapping("/sign-out")
    public ResponseEntity<Void> signOut(@CookieValue(name = PortalSessionInterceptor.COOKIE, required = false) String token) {
        if (token != null) {
            service.signOut(token);
        }
        return withCookie("", Duration.ZERO);
    }

    /** SameSite=Strict keeps other sites from acting as the client, as with the staff session. */
    private ResponseEntity<Void> withCookie(String value, Duration maxAge) {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE,
                ResponseCookie.from(PortalSessionInterceptor.COOKIE, value)
                        .httpOnly(true).secure(properties.security().secureCookies()).sameSite("Strict")
                        .path("/api/v1/portal").maxAge(maxAge).build().toString()).build();
    }
}
