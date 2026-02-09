package com.jiangjiang.diagnosis.domain.user.repository;

import com.jiangjiang.diagnosis.domain.user.entity.UserToken;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserTokenRepository extends ReactiveCrudRepository<UserToken, String> {
}
