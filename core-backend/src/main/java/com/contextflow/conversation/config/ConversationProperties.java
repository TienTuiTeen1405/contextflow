package com.contextflow.conversation.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties("contextflow.conversation")
public class ConversationProperties {
    private boolean lockSourceOnRollover = true;
}
