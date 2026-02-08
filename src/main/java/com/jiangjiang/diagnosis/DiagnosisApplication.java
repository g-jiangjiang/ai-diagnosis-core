package com.jiangjiang.diagnosis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;

@SpringBootApplication
@EnableR2dbcRepositories // 开启 Reactive Repository 扫描
public class DiagnosisApplication {

    public static void main(String[] args) {
        // 在 Main 方法最开始也可以调用 BlockHound，但在 Config 中调用更符合 Spring 管理习惯
        SpringApplication.run(DiagnosisApplication.class, args);
    }
}