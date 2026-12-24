package com.lawfirm.backend.document;

import com.lawfirm.backend.common.exception.BusinessRuleException;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/** Accepts a file only when its extension is allowed and its first bytes match that extension. */
public final class FileInspector {

    public enum Kind {
        PDF("application/pdf", "25504446", "pdf"),
        DOC("application/msword", "d0cf11e0", "doc"),
        DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "504b0304", "docx"),
        JPEG("image/jpeg", "ffd8ff", "jpg", "jpeg"),
        PNG("image/png", "89504e47", "png");

        private final String mimeType;
        private final byte[] signature;
        private final Set<String> extensions;

        Kind(String mimeType, String signature, String... extensions) {
            this.mimeType = mimeType;
            this.signature = HexFormat.of().parseHex(signature);
            this.extensions = Set.of(extensions);
        }

        public String mimeType() {
            return mimeType;
        }

        public String extension() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Set<Kind> DOCUMENTS = Set.of(Kind.values());
    public static final Set<Kind> IMAGES = Set.of(Kind.JPEG, Kind.PNG);

    private FileInspector() {
    }

    public static Kind inspect(MultipartFile file, Set<Kind> allowed) {
        String extension = StringUtils.getFilenameExtension(originalName(file));
        String lower = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(8);
        } catch (IOException e) {
            throw BusinessRuleException.badRequest("Không đọc được tệp");
        }
        return allowed.stream()
                .filter(k -> k.extensions.contains(lower))
                .filter(k -> head.length >= k.signature.length
                        && Arrays.equals(Arrays.copyOf(head, k.signature.length), k.signature))
                .findFirst()
                .orElseThrow(() -> BusinessRuleException.badRequest("Định dạng tệp không được hỗ trợ"));
    }

    /** The bare file name: no client path, no control characters, at most 255 characters. */
    public static String originalName(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "").trim();
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
