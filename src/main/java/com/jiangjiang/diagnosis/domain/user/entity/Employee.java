package com.jiangjiang.diagnosis.domain.user.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Table("employees")
public class Employee {
    @Id
    private Long id;
    private String username;

    @Column("password_hash")
    private String passwordHash; // BCrypt hash

    private String role; // ADMIN, SUPPORT

    @Column("employee_id")
    private String employeeId; // e.g., EMP-001

    @org.springframework.data.annotation.Transient
    private String token;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;
}
