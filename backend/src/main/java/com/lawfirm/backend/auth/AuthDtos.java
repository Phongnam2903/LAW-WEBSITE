package com.lawfirm.backend.auth;

import com.lawfirm.backend.user.UserDtos;
import com.lawfirm.backend.user.UserDtos.UserResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    /** The refresh token travels only in the HttpOnly cookie, never in the body. */
    public record TokenResponse(String accessToken, long expiresIn, UserResponse user) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record VerifyCodeRequest(@NotBlank @Email String email, @NotNull @Pattern(regexp = "\\d{6}") String code) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Email String email,
            @NotNull @Pattern(regexp = "\\d{6}") String code,
            @NotNull @Pattern(regexp = UserDtos.PASSWORD_REGEX, message = UserDtos.PASSWORD_MESSAGE) String newPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotNull @Pattern(regexp = UserDtos.PASSWORD_REGEX, message = UserDtos.PASSWORD_MESSAGE) String newPassword) {
    }
}
