package com.contextflow.export.renderer;

import com.contextflow.export.dto.ConversationDocument;
import com.contextflow.export.dto.ExportDocument;
import com.contextflow.export.dto.ExportFormat;
import com.contextflow.export.dto.PersonalIntelligenceDocument;
import com.contextflow.export.dto.ProjectArchiveDocument;
import com.contextflow.export.dto.ProjectConfigurationDocument;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

/** Turns an export document into the bytes of a Markdown or JSON file. */
@Component
public class ExportRenderer {
    private final ObjectWriter jsonWriter;

    public ExportRenderer(ObjectMapper objectMapper) {
        SimpleModule redaction = new SimpleModule();
        redaction.addSerializer(String.class, new RedactingStringSerializer());
        this.jsonWriter =
                objectMapper.copy().registerModule(redaction).writerWithDefaultPrettyPrinter();
    }

    public byte[] render(ExportDocument document, ExportFormat format) {
        return switch (format) {
            case JSON -> json(document);
            case MARKDOWN -> markdown(document);
        };
    }

    private byte[] json(ExportDocument document) {
        try {
            return jsonWriter.writeValueAsBytes(document);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize the export document.", ex);
        }
    }

    private static byte[] markdown(ExportDocument document) {
        MarkdownBuilder md = new MarkdownBuilder();
        switch (document) {
            case ProjectArchiveDocument archive -> ProjectArchiveMarkdown.write(md, archive);
            case ConversationDocument conversation -> ConversationMarkdown.write(md, conversation);
            case PersonalIntelligenceDocument personal -> IntelligenceMarkdown.write(md, personal);
            case ProjectConfigurationDocument project -> IntelligenceMarkdown.write(md, project);
            default ->
                    throw new IllegalArgumentException(
                            "No Markdown layout for " + document.getClass().getSimpleName());
        }
        return SecretRedactor.redact(md.toString()).getBytes(StandardCharsets.UTF_8);
    }

    private static final class RedactingStringSerializer extends StdSerializer<String> {
        private static final long serialVersionUID = 1L;

        private RedactingStringSerializer() {
            super(String.class);
        }

        @Override
        public void serialize(String value, JsonGenerator generator, SerializerProvider provider)
                throws IOException {
            generator.writeString(SecretRedactor.redact(value));
        }
    }
}
