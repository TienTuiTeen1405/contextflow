package com.contextflow.ai.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.common.config.AiServiceProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

class GenerateAiClientTest {
    @Test
    void configuresHttp11ForGenerateRequests() {
        var properties = new AiServiceProperties();
        properties.setBaseUrl(URI.create("http://localhost:8000"));
        var client = new GenerateAiClient(properties, new MockEnvironment(), new ObjectMapper());

        try (var http = (HttpClient) ReflectionTestUtils.getField(client, "http")) {
            assertEquals(HttpClient.Version.HTTP_1_1, http.version());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void buildsBoundedOneBasedSchemaAndInstructionForChapterTopicDetection() {
        String instruction = GenerateAiClient.buildInstruction(true, 3);
        assertTrue(instruction.contains("3"));
        assertTrue(instruction.contains("first=1"));
        assertTrue(instruction.contains("last=3"));

        Map<String, Object> topicSchema = GenerateAiClient.buildResponseSchema(true, 3);
        Map<String, Object> topicProps = (Map<String, Object>) topicSchema.get("properties");
        Map<String, Object> chapters = (Map<String, Object>) topicProps.get("chapters");
        assertEquals(1, chapters.get("minItems"));
        assertEquals(3, chapters.get("maxItems"));

        Map<String, Object> itemSchema = (Map<String, Object>) chapters.get("items");
        Map<String, Object> itemProps = (Map<String, Object>) itemSchema.get("properties");
        Map<String, Object> first = (Map<String, Object>) itemProps.get("first");
        Map<String, Object> last = (Map<String, Object>) itemProps.get("last");
        assertEquals(1, first.get("minimum"));
        assertEquals(3, first.get("maximum"));
        assertEquals(1, last.get("minimum"));
        assertEquals(3, last.get("maximum"));

        Map<String, Object> summarySchema = GenerateAiClient.buildResponseSchema(false, 3);
        Map<String, Object> summaryProps = (Map<String, Object>) summarySchema.get("properties");
        assertTrue(summaryProps.containsKey("summary"));
    }
}
