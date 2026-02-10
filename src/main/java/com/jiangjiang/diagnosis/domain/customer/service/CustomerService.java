package com.jiangjiang.diagnosis.domain.customer.service;

import com.jiangjiang.diagnosis.domain.customer.entity.Customer;
import com.jiangjiang.diagnosis.domain.customer.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 客户业务服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository repository;

    /**
     * 智能查询客户
     * 根据关键词模糊匹配 name/phone/company
     * 
     * @param keyword 查询关键词
     * @return 匹配的客户列表
     */
    public Flux<Customer> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Flux.empty();
        }

        log.info(">>> 客户查询: keyword={}", keyword);

        // TODO: 实际对接 CRM 数据库
        // 现阶段返回 Mock 数据用于演示
        return generateMockData(keyword);
    }

    /**
     * Mock 数据生成器
     * 保留演示功能，但结构标准化
     */
    private Flux<Customer> generateMockData(String keyword) {
        return Mono.delay(Duration.ofMillis(100)) // 模拟数据库查询延迟
                .flatMapMany(tick -> {
                    // 场景 1: 张三 - 冻结状态
                    if (keyword.contains("张三")) {
                        return Flux.just(Customer.builder()
                                .id(1001L)
                                .name("张三")
                                .phone("13800138001")
                                .company("测试公司A")
                                .status("FREEZED")
                                .level("高风险用户")
                                .ownerId(null)
                                .createdAt(LocalDateTime.now().minusDays(180))
                                .updatedAt(LocalDateTime.now())
                                .build());
                    }

                    // 场景 2: 李四 - 公海池
                    if (keyword.contains("李四")) {
                        return Flux.just(Customer.builder()
                                .id(1002L)
                                .name("李四")
                                .phone("13800138002")
                                .company("测试公司B")
                                .status("PUBLIC_POOL")
                                .level("普通客户")
                                .ownerId(null)
                                .createdAt(LocalDateTime.now().minusDays(30))
                                .updatedAt(LocalDateTime.now())
                                .build());
                    }

                    // 场景 3: 王五 - 正常激活
                    if (keyword.contains("王五")) {
                        return Flux.just(Customer.builder()
                                .id(1003L)
                                .name("王五")
                                .phone("13800138003")
                                .company("测试公司C")
                                .status("ACTIVE")
                                .level("VIP")
                                .ownerId("sales_001")
                                .createdAt(LocalDateTime.now().minusDays(365))
                                .updatedAt(LocalDateTime.now())
                                .build());
                    }

                    // 场景 4: 手机号查询
                    if (keyword.matches("^1[3-9]\\d{9}$")) {
                        return Flux.just(Customer.builder()
                                .id((long) keyword.hashCode())
                                .name("手机号客户-" + keyword.substring(7))
                                .phone(keyword)
                                .company("未知公司")
                                .status("ACTIVE")
                                .level("普通客户")
                                .ownerId("sales_002")
                                .createdAt(LocalDateTime.now().minusDays(10))
                                .updatedAt(LocalDateTime.now())
                                .build());
                    }

                    // 场景 5: 公司名查询
                    if (keyword.contains("公司") || keyword.contains("企业")) {
                        return Flux.just(Customer.builder()
                                .id((long) Math.abs(keyword.hashCode() % 10000))
                                .name("企业客户代表")
                                .phone("13900000000")
                                .company(keyword)
                                .status("ACTIVE")
                                .level("VIP")
                                .ownerId("sales_003")
                                .createdAt(LocalDateTime.now().minusDays(100))
                                .updatedAt(LocalDateTime.now())
                                .build());
                    }

                    // 默认: 未找到
                    log.warn("未找到匹配的客户: {}", keyword);
                    return Flux.empty();
                });
    }
}
