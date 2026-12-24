package com.lawfirm.backend.document;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Sends uploads to clamd with its INSTREAM command. An unreachable scanner refuses the file: it never passes unscanned. */
@Component
public class VirusScanner {

    private static final Logger log = LoggerFactory.getLogger(VirusScanner.class);
    private static final int TIMEOUT_MS = 30_000;

    private final AppProperties.Antivirus config;

    public VirusScanner(AppProperties properties) {
        this.config = properties.antivirus();
        if (config.host().isBlank()) {
            log.warn("CLAMAV_HOST chưa được đặt: tệp tải lên không được quét virus");
        }
    }

    public void requireClean(MultipartFile file) {
        if (config.host().isBlank()) {
            return;
        }
        String verdict;
        try (InputStream in = file.getInputStream()) {
            verdict = scan(in);
        } catch (IOException e) {
            log.error("Không quét được tệp tải lên", e);
            throw new BusinessRuleException(HttpStatus.SERVICE_UNAVAILABLE, "scan_unavailable",
                    "Hiện chưa kiểm tra an toàn được tệp. Vui lòng thử lại sau ít phút.");
        }
        if (verdict.endsWith("FOUND")) {
            log.warn("Chặn tệp nhiễm mã độc: {}", verdict);
            throw BusinessRuleException.badRequest("Tệp bị từ chối vì có dấu hiệu chứa mã độc");
        }
        if (!verdict.endsWith("OK")) {
            log.error("clamd trả lời: {}", verdict);
            throw new BusinessRuleException(HttpStatus.SERVICE_UNAVAILABLE, "scan_unavailable",
                    "Hiện chưa kiểm tra an toàn được tệp. Vui lòng thử lại sau ít phút.");
        }
    }

    /** Each chunk goes with its length in front; a zero length ends the stream. */
    private String scan(InputStream content) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(config.host(), config.port()), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
            byte[] buffer = new byte[64 * 1024];
            for (int read = content.read(buffer); read != -1; read = content.read(buffer)) {
                out.writeInt(read);
                out.write(buffer, 0, read);
            }
            out.writeInt(0);
            out.flush();
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.US_ASCII).replace("\0", "").trim();
        }
    }
}
