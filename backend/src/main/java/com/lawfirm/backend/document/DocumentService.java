package com.lawfirm.backend.document;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.cases.CaseAccess;
import com.lawfirm.backend.cases.CaseActivity;
import com.lawfirm.backend.cases.CaseActivityRepository;
import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.storage.StorageService;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final Duration DOWNLOAD_LINK_TTL = Duration.ofMinutes(5);

    private final DocumentRepository documents;
    private final CaseActivityRepository activities;
    private final CaseAccess caseAccess;
    private final LeadAccess leadAccess;
    private final StorageService storage;
    private final UserRepository users;
    private final AuditService audit;

    /** A case also shows the files that came with its original lead. */
    public List<Document> list(String caseId, String leadId) {
        requireOneTarget(caseId, leadId);
        if (StringUtils.hasText(caseId)) {
            return documents.findActive(caseId, caseAccess.get(caseId).getLead().getId());
        }
        leadAccess.get(leadId);
        return documents.findActive(null, leadId);
    }

    @Transactional
    public Document upload(String caseId, String leadId, MultipartFile file) {
        requireOneTarget(caseId, leadId);
        User uploader = users.getReferenceById(CurrentUser.require().id());
        Document document;
        if (StringUtils.hasText(caseId)) {
            LegalCase legalCase = caseAccess.get(caseId);
            document = store(legalCase.getId(), null, uploader, file);
            activities.save(new CaseActivity(caseId, uploader, CaseActivity.Type.DOCUMENT,
                    "Tải lên: " + document.getOriginalName()));
        } else {
            document = store(null, leadAccess.get(leadId).getId(), uploader, file);
        }
        audit.record("UPLOAD", "DOCUMENT", document.getId(), null, Map.of("name", document.getOriginalName()));
        return document;
    }

    @Transactional
    public void attachFromGuest(Lead lead, MultipartFile file) {
        store(null, lead.getId(), null, file);
    }

    @Transactional
    public URL downloadUrl(String id) {
        Document document = getPermitted(id);
        audit.record("DOWNLOAD", "DOCUMENT", id, null, null);
        return storage.presignedDownloadUrl(document.getStorageKey(), document.getOriginalName(), DOWNLOAD_LINK_TTL);
    }

    /** Hides the document only. The stored file stays until a retention policy is approved (OQ-07, OQ-08). */
    @Transactional
    public void delete(String id) {
        Document document = getPermitted(id);
        document.setDeletedAt(Instant.now());
        audit.record("DELETE", "DOCUMENT", id, Map.of("name", document.getOriginalName()), null);
    }

    private Document getPermitted(String id) {
        Document document = documents.findActive(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu"));
        if (document.getCaseId() != null) {
            caseAccess.get(document.getCaseId());
        } else {
            requireLeadOrItsCase(document.getLeadId());
        }
        return document;
    }

    /** A lawyer added to a case may read the lead's files even if the lead was never assigned to them. */
    private void requireLeadOrItsCase(String leadId) {
        String caseId = caseAccess.findIdByLead(leadId);
        if (caseId != null) {
            caseAccess.get(caseId);
        } else {
            leadAccess.get(leadId);
        }
    }

    private Document store(String caseId, String leadId, User uploader, MultipartFile file) {
        FileInspector.Kind kind = FileInspector.inspect(file, FileInspector.DOCUMENTS);
        String folder = caseId != null ? "cases/" + caseId : "leads/" + leadId;
        Document document = new Document();
        document.setCaseId(caseId);
        document.setLeadId(leadId);
        document.setUploadedBy(uploader);
        document.setOriginalName(FileInspector.originalName(file));
        document.setStorageKey(folder + "/" + UUID.randomUUID() + "." + kind.extension());
        document.setMimeType(kind.mimeType());
        document.setSizeBytes(file.getSize());
        documents.saveAndFlush(document);
        try (InputStream in = file.getInputStream()) {
            storage.put(document.getStorageKey(), in, file.getSize(), kind.mimeType());
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the uploaded file", e);
        }
        return document;
    }

    private static void requireOneTarget(String caseId, String leadId) {
        if (StringUtils.hasText(caseId) == StringUtils.hasText(leadId)) {
            throw BusinessRuleException.badRequest("Cần đúng một trong hai: caseId hoặc leadId");
        }
    }
}
