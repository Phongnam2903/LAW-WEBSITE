package com.lawfirm.backend.common.util;

import java.security.SecureRandom;

/** One-time codes sent by email. */
public final class SixDigitCode {

    private static final SecureRandom RANDOM = new SecureRandom();

    private SixDigitCode() {
    }

    public static String next() {
        return "%06d".formatted(RANDOM.nextInt(1_000_000));
    }

    /** Keyed with the server secret: a bare hash of six digits could be reversed by trying them all. */
    public static String hash(String secret, String owner, String code) {
        return Hashes.sha256(secret + ":" + owner + ":" + code);
    }
}
