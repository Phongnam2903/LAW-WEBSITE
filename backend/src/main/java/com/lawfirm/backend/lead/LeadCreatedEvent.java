package com.lawfirm.backend.lead;

public record LeadCreatedEvent(String leadId, String fullName, LeadUrgency urgency) {
}
