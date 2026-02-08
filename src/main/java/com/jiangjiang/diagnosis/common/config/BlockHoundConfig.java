package com.jiangjiang.diagnosis.common.config;

import org.springframework.context.annotation.Configuration;
import reactor.blockhound.BlockHound;

import jakarta.annotation.PostConstruct;

@Configuration
public class BlockHoundConfig {

    @PostConstruct
    public void init() {
        // 安装 BlockHound 探针
        BlockHound.builder()
                // 允许部分安全的阻塞调用（例如 SSL 握手时的随机数生成）
                .allowBlockingCallsInside("java.util.UUID", "randomUUID")
                .allowBlockingCallsInside("java.io.FileInputStream", "readBytes")
                // 如果引入了某些不规范的第三方库，需要在这里加白名单
                .install();

        System.out.println(">>> [System] BlockHound installed. Blocking calls in Reactor threads will throw exceptions.");
    }
}