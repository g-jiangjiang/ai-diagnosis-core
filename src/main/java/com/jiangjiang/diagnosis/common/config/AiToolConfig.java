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
    @Description("【核心工具】当对话中出现客户姓名、手机号或公司名时，调用此工具查询实时档案、状态及潜在冲突原因。若用户提到多个客户(如客户合并场景)，应对每个客户分别调用。")
    public java.util.function.Function<CustomerTool.Request, CustomerTool.Response> customerQueryFunction(
            com.jiangjiang.diagnosis.domain.customer.service.CustomerService customerService) {
        return new CustomerTool(customerService);
    }

    /**
     * 虚拟工具：用于触发“建议创建工单”的信号
     * AI 调用此工具即代表其判定当前问题需要人工介入，代码将拦截此信号并弹出 UI 按钮
     */
    @Bean
    @Description("当诊断陷入僵局、工具返回异常或确认无法通过自动化手段解决问题时，调用此工具向用户推荐创建售后工单。")
    public java.util.function.Function<String, String> suggestTicketFunction() {
        return reason -> "已接收工单建议信号，正在准备 UI 响应。原因: " + reason;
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