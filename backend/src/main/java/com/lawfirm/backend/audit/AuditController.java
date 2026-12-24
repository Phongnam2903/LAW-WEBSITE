package com.lawfirm.backend.audit;

import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AuditController {

    private final AuditLogRepository logs;
    private final UserRepository users;

    public record AuditLogResponse(String id, String userId, String userEmail, String action, String entityType,
                                   String entityId, String previousValue, String newValue, String ipAddress,
                                   Instant createdAt) {
    }

    @GetMapping
    public PageResponse<AuditLogResponse> list(@RequestParam(required = false) String userId,
                                               @RequestParam(required = false) String action,
                                               @RequestParam(required = false) String entityType,
                                               @RequestParam(required = false) String entityId,
                                               @RequestParam(required = false) Instant from,
                                               @RequestParam(required = false) Instant to,
                                               @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AuditLog> page = logs.search(userId, action, entityType, entityId, from, to, pageable);
        Map<String, String> emails = users.findAllById(page.stream().map(AuditLog::getUserId)
                        .filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, User::getEmail));
        return PageResponse.of(page, a -> new AuditLogResponse(a.getId(), a.getUserId(),
                a.getUserId() == null ? null : emails.get(a.getUserId()), a.getAction(), a.getEntityType(),
                a.getEntityId(), a.getPreviousValue(), a.getNewValue(), a.getIpAddress(), a.getCreatedAt()));
    }
}
