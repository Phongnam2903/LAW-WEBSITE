package com.lawfirm.backend.cases;

import java.util.Set;

public enum CaseStatus {
    OPEN, IN_PROGRESS, ON_HOLD, CLOSED;

    /** Reopening (CLOSED to IN_PROGRESS) is further limited to administrators in {@link CaseService}. */
    public Set<CaseStatus> targets() {
        return switch (this) {
            case OPEN, ON_HOLD -> Set.of(IN_PROGRESS, CLOSED);
            case IN_PROGRESS -> Set.of(ON_HOLD, CLOSED);
            case CLOSED -> Set.of(IN_PROGRESS);
        };
    }
}
