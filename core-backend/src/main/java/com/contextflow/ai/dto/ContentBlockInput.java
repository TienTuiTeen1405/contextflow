package com.contextflow.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContentBlockInput {
    @NotBlank private String type;
    private String text;

    @Size(max = 64)
    private String quoteRefId;

    @JsonIgnore
    @AssertTrue(message = "Invalid content block.")
    public boolean isValidShape() {
        if ("TEXT".equals(type)) {
            return text != null && quoteRefId == null;
        }
        if ("QUOTE_REF".equals(type)) {
            return quoteRefId != null && !quoteRefId.isBlank() && text == null;
        }
        return false;
    }

    public static ContentBlockInput text(String value) {
        return ContentBlockInput.builder().type("TEXT").text(value).build();
    }

    public static ContentBlockInput quoteRef(String quoteRefId) {
        return ContentBlockInput.builder().type("QUOTE_REF").quoteRefId(quoteRefId).build();
    }
}
