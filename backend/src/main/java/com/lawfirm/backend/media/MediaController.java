package com.lawfirm.backend.media;

import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.document.FileInspector;
import com.lawfirm.backend.document.VirusScanner;
import com.lawfirm.backend.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/** Images for the public website. The bucket stays private: the bytes are served from here. */
@RestController
@RequestMapping("/media")
@RequiredArgsConstructor
public class MediaController {

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final MediaRepository media;
    private final StorageService storage;
    private final VirusScanner scanner;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','CONTENT_CREATOR')")
    public Map<String, String> upload(@RequestPart("file") MultipartFile file) throws IOException {
        FileInspector.Kind kind = FileInspector.inspect(file, FileInspector.IMAGES);
        if (file.getSize() > MAX_BYTES) {
            throw BusinessRuleException.badRequest("Ảnh tối đa 5MB");
        }
        scanner.requireClean(file);
        String key = "media/" + UUID.randomUUID() + "." + kind.extension();
        try (InputStream in = file.getInputStream()) {
            storage.put(key, in, file.getSize(), kind.mimeType());
        }
        Media saved = media.save(new Media(key, kind.mimeType(), file.getSize(), CurrentUser.require().id()));
        return Map.of("id", saved.getId(), "url", "/api/v1/media/" + saved.getId());
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> get(@PathVariable String id) {
        Media item = media.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ảnh"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(item.getMimeType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable())
                .body(storage.get(item.getStorageKey()));
    }
}
