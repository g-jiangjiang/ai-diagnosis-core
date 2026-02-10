package com.jiangjiang.diagnosis.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemory;

@Configuration
public class AiConfig {

    /**
     * 修复 DashScopeAutoConfiguration 报错
     * Spring AI Alibaba 依赖 RestClient 发起同步 HTTP 请求，
     * 但 WebFlux 项目默认只有 WebClient，需手动注册 RestClient.Builder。
     */
    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

}