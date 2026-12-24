package com.lawfirm.backend.document;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/documents")
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')")
public class DocumentController {

    private final DocumentService service;

    @GetMapping
    public List<DocumentResponse> list(@RequestParam(required = false) String caseId,
                                       @RequestParam(required = false) String leadId) {
        return service.list(caseId, leadId).stream().map(DocumentResponse::of).toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse upload(@RequestPart("file") MultipartFile file,
                                   @RequestParam(required = false) String caseId,
                                   @RequestParam(required = false) String leadId) {
        return DocumentResponse.of(service.upload(caseId, leadId, file));
    }

    @GetMapping("/{id}/download")
    public Map<String, String> download(@PathVariable String id) {
        return Map.of("url", service.downloadUrl(id).toString());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT')")
    public void delete(@PathVariable String id) {
        service.delete(id);
    }

    public record UpdateDocumentRequest(@NotNull Boolean clientVisible) {
    }

    /** Shows the document to the client in the portal, or hides it again. */
    @PatchMapping("/{id}")
    public DocumentResponse update(@PathVariable String id, @Valid @RequestBody UpdateDocumentRequest request) {
        return DocumentResponse.of(service.setClientVisible(id, request.clientVisible()));
    }
}
