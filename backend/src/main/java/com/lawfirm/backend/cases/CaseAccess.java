package com.lawfirm.backend.cases;

import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.user.RoleName;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Record scope of cases: administrators and assistants see all, a lawyer only the assigned ones. */
@Component
@RequiredArgsConstructor
public class CaseAccess {

    private final CaseRepository cases;

    public LegalCase get(String id) {
        return permitted(cases.findActive(id));
    }

    public LegalCase lock(String id) {
        return permitted(cases.lockActive(id));
    }

    /** The case opened from a lead, or null. Not access-checked: follow with {@link #get}. */
    public String findIdByLead(String leadId) {
        return cases.findIdByLeadId(leadId).orElse(null);
    }

    /** Out-of-scope records answer 404, the same as missing ones, so their existence is not disclosed. */
    private static LegalCase permitted(Optional<LegalCase> legalCase) {
        CurrentUser user = CurrentUser.require();
        return legalCase.filter(c -> user.is(RoleName.SUPER_ADMIN) || user.is(RoleName.LEGAL_ASSISTANT)
                        || (user.is(RoleName.LAWYER)
                        && c.getLawyers().stream().anyMatch(l -> l.getId().equals(user.id()))))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ vụ việc"));
    }
}
