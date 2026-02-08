package com.jiangjiang.diagnosis.domain.user.repository;

import com.jiangjiang.diagnosis.domain.user.entity.EndUser;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface EndUserRepository extends ReactiveCrudRepository<EndUser, Long> {
    Mono<EndUser> findByUsername(String username);
}
