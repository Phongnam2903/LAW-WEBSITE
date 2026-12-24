package com.lawfirm.backend.invoice;

import java.util.Set;

public enum InvoiceStatus {
    DRAFT, SENT, PAID, VOID;

    public Set<InvoiceStatus> targets() {
        return switch (this) {
            case DRAFT -> Set.of(SENT, VOID);
            case SENT -> Set.of(PAID, VOID);
            case PAID, VOID -> Set.of();
        };
    }
}
