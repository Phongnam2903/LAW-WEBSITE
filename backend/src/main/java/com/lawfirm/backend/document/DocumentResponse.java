package com.lawfirm.backend.document;

import com.lawfirm.backend.user.UserDtos.UserSummary;

import java.time.Instant;

public record DocumentResponse(String id, String caseId, String leadId, String originalName, String mimeType,
                               long sizeBytes, UserSummary uploadedBy, Instant uploadedAt, boolean clientVisible) {

    public static DocumentResponse of(Document d) {
        return new DocumentResponse(d.getId(), d.getCaseId(), d.getLeadId(), d.getOriginalName(), d.getMimeType(),
                d.getSizeBytes(), UserSummary.of(d.getUploadedBy()), d.getCreatedAt(), d.isClientVisible());
    }
}
