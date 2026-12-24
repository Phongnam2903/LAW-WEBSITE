package com.lawfirm.backend.lead;

import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.user.RoleName;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Record scope of leads: administrators and assistants see all, a lawyer only the assigned ones. */
@Component
@RequiredArgsConstructor
public class LeadAccess {

    private final LeadRepository leads;

    /** The user id to filter by, or null when the user may see everything. */
    public static String scopeOf(CurrentUser user) {
        return switch (user.role()) {
            case SUPER_ADMIN, LEGAL_ASSISTANT -> null;
            case LAWYER, CONTENT_CREATOR -> user.id();
        };
    }

    public Lead get(String id) {
        return permitted(leads.findActive(id));
    }

    public Lead lock(String id) {
        return permitted(leads.lockActive(id));
    }

    /** Out-of-scope records answer 404, the same as missing ones, so their existence is not disclosed. */
    private static Lead permitted(Optional<Lead> lead) {
        CurrentUser user = CurrentUser.require();
        return lead.filter(l -> user.is(RoleName.SUPER_ADMIN) || user.is(RoleName.LEGAL_ASSISTANT)
                        || (user.is(RoleName.LAWYER) && l.getAssignedTo() != null
                        && l.getAssignedTo().getId().equals(user.id())))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu tư vấn"));
    }
}
