package com.lawfirm.backend.common.util;

import java.security.SecureRandom;

/** Codes that people read out over the phone or type into a bank transfer. */
public final class ReferenceCodes {

    /** No 0/O or 1/I. */
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();

    private ReferenceCodes() {
    }

    public static String random(int length) {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < length; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
