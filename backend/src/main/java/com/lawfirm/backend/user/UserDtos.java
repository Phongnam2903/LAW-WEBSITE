package com.lawfirm.backend.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {

    public static final String PASSWORD_REGEX = "^(?=.*\\p{L})(?=.*\\d).{10,72}$";
    public static final String PASSWORD_MESSAGE = "Mật khẩu cần 10-72 ký tự, gồm cả chữ và số";

    private UserDtos() {
    }

    public record UserResponse(String id, String email, String fullName, RoleName roleId, boolean isActive,
                               Instant createdAt, boolean twoFactorEnabled) {
        public static UserResponse of(User u) {
            return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isActive(), u.getCreatedAt(),
                    u.isTwoFactorEnabled());
        }
    }

    /** What colleagues may see of each other, e.g. in assignment pickers. */
    public record UserSummary(String id, String fullName, RoleName roleId) {
        public static UserSummary of(User u) {
            return u == null ? null : new UserSummary(u.getId(), u.getFullName(), u.getRole());
        }
    }

    public record CreateUserRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 255) String fullName,
            @NotNull RoleName roleId,
            @NotNull @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE) String password) {
    }

    /** Absent fields stay unchanged. {@code resetTwoFactor} helps someone who lost their authenticator. */
    public record UpdateUserRequest(
            @Size(min = 1, max = 255) String fullName,
            RoleName roleId,
            Boolean isActive,
            @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE) String password,
            Boolean resetTwoFactor) {
    }
}
