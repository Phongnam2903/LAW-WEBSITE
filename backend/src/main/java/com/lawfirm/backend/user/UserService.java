package com.lawfirm.backend.user;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.auth.RefreshTokenRepository;
import com.lawfirm.backend.auth.TwoFactorService;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.user.UserDtos.CreateUserRequest;
import com.lawfirm.backend.user.UserDtos.UpdateUserRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final TwoFactorService twoFactor;

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public User get(String id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
    }

    /** The user a lead or case may be handed to: active, and holding one of {@code allowed}. */
    public User getAssignable(String id, List<RoleName> allowed) {
        User user = users.findById(id).orElse(null);
        if (user == null || !user.canSignIn() || !allowed.contains(user.getRole())) {
            throw BusinessRuleException.badRequest("Người được phân công không hợp lệ");
        }
        return user;
    }

    @Transactional
    public User create(CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw BusinessRuleException.conflict("Email này đã được sử dụng");
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setRole(request.roleId());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        users.save(user);
        audit.record("CREATE", "USER", user.getId(), null, snapshot(user));
        return user;
    }

    @Transactional
    public User update(String id, UpdateUserRequest request) {
        User user = get(id);
        Map<String, Object> before = snapshot(user);
        boolean losesAdmin = user.getRole() == RoleName.SUPER_ADMIN && user.isActive()
                && ((request.roleId() != null && request.roleId() != RoleName.SUPER_ADMIN)
                || Boolean.FALSE.equals(request.isActive()));
        if (losesAdmin) {
            if (id.equals(CurrentUser.require().id())) {
                throw BusinessRuleException.conflict("Bạn không thể tự hạ quyền hoặc khóa tài khoản của mình");
            }
            if (users.countByRoleAndActiveTrue(RoleName.SUPER_ADMIN) <= 1) {
                throw BusinessRuleException.conflict("Hệ thống phải còn ít nhất một quản trị viên hoạt động");
            }
        }
        if (request.fullName() != null) {
            user.setFullName(request.fullName().trim());
        }
        if (request.roleId() != null) {
            user.setRole(request.roleId());
        }
        if (request.isActive() != null) {
            user.setActive(request.isActive());
        }
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            audit.record("RESET_PASSWORD", "USER", id, null, null);
        }
        if (Boolean.TRUE.equals(request.resetTwoFactor()) && user.isTwoFactorEnabled()) {
            twoFactor.clear(user);
            audit.record("DISABLE_2FA", "USER", id, null, null);
        }
        if (request.password() != null || !user.isActive()) {
            refreshTokens.deleteByUserId(id);
        }
        Map<String, Object> after = snapshot(user);
        if (!before.equals(after)) {
            audit.record("UPDATE", "USER", id, before, after);
        }
        return user;
    }

    private static Map<String, Object> snapshot(User user) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("email", user.getEmail());
        values.put("fullName", user.getFullName());
        values.put("role", user.getRole());
        values.put("active", user.isActive());
        return values;
    }
}
