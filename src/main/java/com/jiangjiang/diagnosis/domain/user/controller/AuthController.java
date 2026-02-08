package com.jiangjiang.diagnosis.domain.user.controller;

import com.jiangjiang.diagnosis.domain.user.entity.Employee;
import com.jiangjiang.diagnosis.domain.user.entity.EndUser;
import com.jiangjiang.diagnosis.domain.user.repository.EmployeeRepository;
import com.jiangjiang.diagnosis.domain.user.repository.EndUserRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import com.jiangjiang.diagnosis.common.model.Result;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@CrossOrigin(origins = "*") // For MVP
public class AuthController {

    @Autowired
    private EndUserRepository endUserRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @PostMapping("/login/user")
    public Mono<Result<EndUser>> loginUser(@RequestBody LoginRequest request) {
        String rawPwd = request.getPassword() != null ? request.getPassword().trim() : "";
        log.info("Login User attempting: {}", request.getUsername());

        return endUserRepository.findByUsername(request.getUsername())
                .map(u -> {
                    boolean match = passwordEncoder.matches(rawPwd, u.getPasswordHash());
                    if (!match) {
                        log.warn("Password mismatch for user: {}", request.getUsername());
                        // For security, usually we don't say "Wrong Password", but for debugging valid
                        // user:
                        return Result.<EndUser>error(401, "密码错误");
                    }
                    u.setPasswordHash(null); // Hide hash
                    return Result.success(u);
                })
                .defaultIfEmpty(Result.error(401, "用户不存在"));
    }

    @PostMapping("/login/admin")
    public Mono<Result<Employee>> loginAdmin(@RequestBody LoginRequest request) {
        String rawPwd = request.getPassword() != null ? request.getPassword().trim() : "";
        System.out.println("Login Admin: " + request.getUsername() + ", PwdLen: " + rawPwd.length());

        return employeeRepository.findByUsername(request.getUsername())
                .filter(u -> passwordEncoder.matches(rawPwd, u.getPasswordHash()))
                .map(u -> {
                    u.setPasswordHash(null); // Hide hash
                    return Result.success(u);
                })
                .defaultIfEmpty(Result.error(401, "管理员账号或密码错误"));
    }

    @Data
    public static class LoginRequest {
        private String username;
        private String password;
    }
}
