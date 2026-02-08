package com.jiangjiang.diagnosis.domain.user.repository;

import com.jiangjiang.diagnosis.domain.user.entity.Employee;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface EmployeeRepository extends ReactiveCrudRepository<Employee, Long> {
    Mono<Employee> findByUsername(String username);

    Flux<Employee> findByRole(String role);
}
