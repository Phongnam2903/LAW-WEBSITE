package com.lawfirm.backend.appointment;

import java.util.Set;

public enum AppointmentStatus {
    PENDING, CONFIRMED, COMPLETED, CANCELED;

    public Set<AppointmentStatus> targets() {
        return switch (this) {
            case PENDING -> Set.of(CONFIRMED, CANCELED);
            case CONFIRMED -> Set.of(COMPLETED, CANCELED);
            case COMPLETED, CANCELED -> Set.of();
        };
    }
}
