package com.contextflow.export.renderer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SecretRedactorTest {
    @Test
    void masksProviderKeysInsideFreeText() {
        assertEquals(
                "key=[REDACTED], other [REDACTED].",
                SecretRedactor.redact(
                        "key=AIzaSyA-fake_key_0123456789, other sk-proj-0123456789abcdefghij."));
    }

    @Test
    void keepsOrdinaryTextUntouched() {
        String text = "Dùng sk-learn cho task-force AI và thư mục AIza.";
        assertEquals(text, SecretRedactor.redact(text));
    }
}
