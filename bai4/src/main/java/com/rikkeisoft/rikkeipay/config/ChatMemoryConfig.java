package com.rikkeisoft.rikkeipay.config;

import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration class that sets up Chat Memory infrastructure for Spring AI.
 * Enables the AI Agent to remember previous conversation turns across multi-turn sessions (Slot Filling).
 */
@Configuration
public class ChatMemoryConfig {

    /**
     * In-memory message window storage for chat history.
     */
    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
                .maxMessages(20)
                .build();
    }

    /**
     * Advisor that intercepts ChatClient requests and injects conversation history
     * keyed by conversationId.
     */
    @Bean
    public MessageChatMemoryAdvisor messageChatMemoryAdvisor(ChatMemory chatMemory) {
        return MessageChatMemoryAdvisor.builder(chatMemory).build();
    }
}
