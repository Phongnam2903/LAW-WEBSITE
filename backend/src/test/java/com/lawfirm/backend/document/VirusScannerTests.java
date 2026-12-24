package com.lawfirm.backend.document;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Speaks the clamd side of INSTREAM on a local socket. */
class VirusScannerTests {

    private static final byte[] CONTENT = new byte[200_000];

    @Test
    void sendsTheWholeFileAndAcceptsACleanOne() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            CompletableFuture<byte[]> received = answer(server, "stream: OK\0");
            assertThatCode(() -> scan(server.getLocalPort())).doesNotThrowAnyException();
            assertThat(received.get()).isEqualTo(CONTENT);
        }
    }

    @Test
    void refusesInfectedFilesAndFilesItCannotScan() throws Exception {
        int port;
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = server.getLocalPort();
            answer(server, "stream: Eicar-Test-Signature FOUND\0");
            assertThatThrownBy(() -> scan(port)).isInstanceOf(BusinessRuleException.class).hasMessageContaining("mã độc");
        }
        assertThatThrownBy(() -> scan(port)).isInstanceOf(BusinessRuleException.class).hasMessageContaining("thử lại");
    }

    private static void scan(int port) {
        AppProperties properties = new AppProperties(null, null, null, null,
                new AppProperties.Antivirus("127.0.0.1", port), null);
        new VirusScanner(properties).requireClean(new MockMultipartFile("file", CONTENT));
    }

    private static CompletableFuture<byte[]> answer(ServerSocket server, String verdict) {
        return CompletableFuture.supplyAsync(() -> {
            try (Socket socket = server.accept()) {
                DataInputStream in = new DataInputStream(socket.getInputStream());
                assertThat(new String(in.readNBytes(10))).isEqualTo("zINSTREAM\0");
                ByteArrayOutputStream content = new ByteArrayOutputStream();
                for (int size = in.readInt(); size > 0; size = in.readInt()) {
                    content.write(in.readNBytes(size));
                }
                socket.getOutputStream().write(verdict.getBytes());
                return content.toByteArray();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
