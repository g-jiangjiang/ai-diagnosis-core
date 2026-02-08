package com.jiangjiang.diagnosis.common.config;

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/**
 * [技术债 - FIXME]
 * 这是一个临时的适配配置。
 * 原因：Spring AI 目前(1.0.0-M1) 的 VectorStore 强依赖阻塞式 JDBC，而本项目核心架构为 WebFlux。
 * 风险：在 Reactive 环境中引入了阻塞 Bean。
 * 演进路线：
 * 1. 短期：通过 Schedulers.boundedElastic() 线程隔离调用。
 * 2. 长期：待 Spring AI 支持 R2DBC 后删除此类；或将 AI 模块拆分为独立微服务。
 */
@Configuration
public class AiJdbcConfig {

    /**
     * 1. 手动读取 application.yml 中的 spring.datasource 配置
     * 修正点：添加 @Primary，解决与 Spring Boot 自动配置的 Bean 冲突问题
     */
    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties dataSourceProperties() {
        return new DataSourceProperties();
    }

    /**
     * 2. 手动创建 DataSource (阻塞式连接池)
     * 因为是 WebFlux 环境，Spring 不会自动创建这个，必须手动 new 出来
     */
    @Bean
    public DataSource dataSource(DataSourceProperties properties) {
        // 使用简单的 DriverManagerDataSource
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName(properties.getDriverClassName());
        dataSource.setUrl(properties.getUrl());
        dataSource.setUsername(properties.getUsername());
        dataSource.setPassword(properties.getPassword());
        return dataSource;
    }

    /**
     * 3. 手动创建 JdbcTemplate
     * 这里的 JdbcTemplate 是给 Spring AI 的 PgVectorStore 用的
     */
    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    /**
     * 4. 事务管理器 (PgVectorStore 初始化可能需要)
     */
    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
}