package com.jiangjiang.diagnosis.common.config;

import com.jiangjiang.diagnosis.domain.engine.tool.CustomerTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

@Configuration
public class AiToolConfig {

    /**
     * ✅ 修正：注册 CRM 客户查询工具
     * 函数名 customerQueryFunction 对应 Orchestrator 里的调用名
     */
    @Bean
    @Description("根据关键词查询 CRM 系统中的客户档案、状态和归属信息")
    public java.util.function.Function<CustomerTool.Request, CustomerTool.Response> customerQueryFunction() {
        return new CustomerTool();
    }

    @Bean
    public ChatMemory chatMemory() {
        return new InMemoryChatMemory();
    }

    @Bean
    public ChatClient chatClient(ChatModel chatModel, ChatMemory chatMemory) {
        return ChatClient.builder(chatModel)
                .defaultAdvisors(new org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor(chatMemory))
                .build();
    }
}