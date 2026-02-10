package com.jiangjiang.diagnosis.domain.customer.repository;

import com.jiangjiang.diagnosis.domain.customer.entity.Customer;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * 客户数据访问层
 */
public interface CustomerRepository extends ReactiveCrudRepository<Customer, Long> {

    /**
     * 根据姓名模糊查询
     */
    Flux<Customer> findByNameContaining(String name);

    /**
     * 根据手机号精确查询
     */
    Flux<Customer> findByPhone(String phone);

    /**
     * 根据企业名称模糊查询
     */
    Flux<Customer> findByCompanyContaining(String company);
}
