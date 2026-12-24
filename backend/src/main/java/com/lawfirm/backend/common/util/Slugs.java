package com.lawfirm.backend.common.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

public final class Slugs {

    private Slugs() {
    }

    /** "Đất đai & Nhà ở" becomes "dat-dai-nha-o". */
    public static String slugify(String text) {
        String ascii = Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        String slug = ascii.replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+)|(-+$)", "");
        if (slug.length() > 200) {
            slug = slug.substring(0, 200).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? "noi-dung" : slug;
    }

    /** Appends -2, -3... until {@code isTaken} says the slug is free. */
    public static String unique(String text, Predicate<String> isTaken) {
        String base = slugify(text);
        String candidate = base;
        for (int i = 2; isTaken.test(candidate); i++) {
            candidate = base + "-" + i;
        }
        return candidate;
    }
}
