package com.lawfirm.backend.audit;

import com.lawfirm.backend.common.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes audit rows in the caller's transaction, so a sensitive change and its record commit or
 * roll back together.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository logs;
    private final JsonMapper json;

    @Transactional
    public void record(String action, String entityType, String entityId, Object previous, Object current) {
        recordAs(CurrentUser.find().map(CurrentUser::id).orElse(null), action, entityType, entityId, previous, current);
    }

    @Transactional
    public void recordAs(String userId, String action, String entityType, String entityId,
                         Object previous, Object current) {
        logs.save(new AuditLog(userId, action, entityType, entityId, toJson(previous), toJson(current), clientIp()));
    }

    private String toJson(Object value) {
        return value == null ? null : json.writeValueAsString(value);
    }

    private static String clientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr() : null;
    }
}
