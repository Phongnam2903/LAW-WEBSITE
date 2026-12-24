package com.lawfirm.backend.invoice;

import java.nio.charset.StandardCharsets;

/** Builds the text of a VietQR transfer code (EMVCo merchant-presented QR, as profiled by NAPAS). */
public final class VietQr {

    private VietQr() {
    }

    /** {@code note} must be plain ASCII letters and digits. */
    public static String of(String bankBin, String accountNumber, long amount, String note) {
        String beneficiary = field("00", bankBin) + field("01", accountNumber);
        String account = field("00", "A000000727") + field("01", beneficiary) + field("02", "QRIBFTTA");
        String payload = field("00", "01") + field("01", "12") + field("38", account) + field("53", "704")
                + field("54", Long.toString(amount)) + field("58", "VN") + field("62", field("08", note)) + "6304";
        return payload + "%04X".formatted(crc16(payload));
    }

    private static String field(String id, String value) {
        return id + "%02d".formatted(value.length()) + value;
    }

    /** CRC-16/CCITT-FALSE. */
    static int crc16(String text) {
        int crc = 0xFFFF;
        for (byte b : text.getBytes(StandardCharsets.US_ASCII)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = ((crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1) & 0xFFFF;
            }
        }
        return crc;
    }
}
