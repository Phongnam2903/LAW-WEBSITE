package com.lawfirm.backend.auth;

import java.time.Instant;

/** Lets API tests act as the user's authenticator app. */
public final class TotpCodes {

    private TotpCodes() {
    }

    public static String now(String secret, int stepOffset) {
        return Totp.codeAt(secret, Instant.now().getEpochSecond() / 30 + stepOffset);
    }
}
