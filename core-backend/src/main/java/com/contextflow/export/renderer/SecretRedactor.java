package com.contextflow.export.renderer;

import java.util.regex.Pattern;

/**
 * Masks provider API keys that a user pasted into chat or knowledge content. Stored credentials are
 * never read by the export module; this only guards free text.
 */
final class SecretRedactor {
    static final String REDACTED = "[REDACTED]";

    private static final Pattern PROVIDER_KEY =
            Pattern.compile("AIza[0-9A-Za-z_-]{10,}|\\bsk-[A-Za-z0-9_-]{20,}");

    private SecretRedactor() {}

    static String redact(String text) {
        return PROVIDER_KEY.matcher(text).replaceAll(REDACTED);
    }
}
