package com.lawfirm.backend.auth;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TotpTests {

    /** "12345678901234567890", the key of the RFC 6238 test vectors. */
    private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    void matchesRfc6238() {
        assertThat(Totp.codeAt(SECRET, 59 / 30)).isEqualTo("287082");
        assertThat(Totp.codeAt(SECRET, 1111111109L / 30)).isEqualTo("081804");
        assertThat(Totp.codeAt(SECRET, 2000000000L / 30)).isEqualTo("279037");
    }

    @Test
    void allowsOneStepOfDriftOnly() {
        Instant now = Instant.ofEpochSecond(1111111109L);
        long step = now.getEpochSecond() / 30;
        assertThat(Totp.matchingStep(SECRET, Totp.codeAt(SECRET, step - 1), now)).isEqualTo(step - 1);
        assertThat(Totp.matchingStep(SECRET, Totp.codeAt(SECRET, step - 3), now)).isEqualTo(-1);
    }

    @Test
    void secretsAreBase32() {
        assertThat(Totp.newSecret()).matches("[A-Z2-7]{32}").isNotEqualTo(Totp.newSecret());
    }
}
