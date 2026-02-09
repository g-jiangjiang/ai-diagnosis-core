package com.jiangjiang.diagnosis.domain.user.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Table("user_tokens")
public class UserToken implements Persistable<String> {
    @Id
    private String token;
    private String userId;
    private LocalDateTime createdAt;

    @Override
    public String getId() {
        return token;
    }

    @Override
    public boolean isNew() {
        return true; // 总是作为新记录插入，因为 Token 是 UUID 且带时间戳，理论上不会碰撞
    }
}
