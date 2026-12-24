package com.lawfirm.backend.lead;

import java.util.Set;

public enum LeadStatus {
    NEW, CONTACTED, QUALIFIED, CONVERTED, LOST;

    /** Statuses reachable by a manual change. CONVERTED is absent: only opening a case sets it. */
    public Set<LeadStatus> manualTargets() {
        return switch (this) {
            case NEW -> Set.of(CONTACTED, LOST);
            case CONTACTED -> Set.of(QUALIFIED, LOST);
            case QUALIFIED -> Set.of(LOST);
            case CONVERTED, LOST -> Set.of();
        };
    }
}
