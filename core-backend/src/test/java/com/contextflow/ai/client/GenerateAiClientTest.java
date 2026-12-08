package com.contextflow.ai.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.contextflow.common.config.AiServiceProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

class GenerateAiClientTest {
    @Test
    void configuresHttp11ForGenerateRequests() {
        var properties = new AiServiceProperties();
        properties.setBaseUrl(URI.create("http://localhost:8000"));
        var client =
                new GenerateAiClient(properties, new MockEnvironment(), new ObjectMapper(), null);

        try (var http = (HttpClient) ReflectionTestUtils.getField(client, "http")) {
            assertEquals(HttpClient.Version.HTTP_1_1, http.version());
        }
    }
}
