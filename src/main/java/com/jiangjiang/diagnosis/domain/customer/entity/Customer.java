package com.jiangjiang.diagnosis.domain.customer.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * CRM 客户实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("crm_customer")
public class Customer {

    @Id
    private Long id;

    /** 客户姓名 */
    private String name;

    /** 手机号 */
    private String phone;

    /** 企业名称 */
    private String company;

    /**
     * 客户状态
     * ACTIVE: 正常
     * FREEZED: 冻结
     * PUBLIC_POOL: 公海池
     */
    private String status;

    /**
     * 客户级别
     * VIP, 普通客户, 高风险用户
     */
    private String level;

    /** 归属销售ID */
    private String ownerId;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
