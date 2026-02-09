package com.jiangjiang.diagnosis.domain.user.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("end_users")
public class EndUser {
    @Id
    private Long id;
    private String username;

    @Column("password_hash")
    private String passwordHash; // BCrypt hash

    private String email;

    @Column("real_name")
    private String realName;

    @Column("tenant_id")
    private Long tenantId;

    @Column("is_vip")
    private Boolean isVip;

    @org.springframework.data.annotation.Transient
    private String token;
}
