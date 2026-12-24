package com.lawfirm.backend.invoice;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VietQrTests {

    @Test
    void checksumMatchesThePublishedVectors() {
        assertThat(VietQr.crc16("123456789")).isEqualTo(0x29B1);
        // The sample transfer code in the NAPAS VietQR specification ends in 2E2E.
        assertThat(VietQr.crc16("00020101021238570010A00000072701270006970403011300110123456780208QRIBFTTA"
                + "530370454061800005802VN62340107NPS68690819thanh toan don hang6304")).isEqualTo(0x2E2E);
    }

    @Test
    void carriesAccountAmountAndNote() {
        assertThat(VietQr.of("970403", "0011012345678", 180000, "PD2026ABC234"))
                .startsWith("00020101021238570010A00000072701270006970403011300110123456780208QRIBFTTA"
                        + "530370454061800005802VN62160812PD2026ABC2346304")
                .matches(".*6304[0-9A-F]{4}");
    }
}
