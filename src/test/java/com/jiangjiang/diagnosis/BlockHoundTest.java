package com.jiangjiang.diagnosis;

import org.junit.jupiter.api.Test;
import reactor.blockhound.BlockHound;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;

/**
 * 验证 BlockHound 是否正确安装
 * 原理：在非阻塞线程中故意执行 Thread.sleep，看是否抛出异常
 */
public class BlockHoundTest {

    static {
        // 手动初始化（模拟 Spring Boot 启动时的行为）
        BlockHound.install();
    }

    @Test
    void blockHoundShouldTrapBlockingCall() {
        Mono<Long> blockingMono = Mono.delay(Duration.ofMillis(10))
                .flatMap(tick -> {
                    try {
                        // 💀 故意犯错：在 Parallel 线程中阻塞
                        Thread.sleep(100);
                        return Mono.just(tick);
                    } catch (InterruptedException e) {
                        return Mono.error(e);
                    }
                });

        StepVerifier.create(blockingMono)
                // 期望抛出 BlockingOperationError
                .expectErrorMatches(e -> e.getClass().getName().contains("BlockingOperationError"))
                .verify();
    }

    @Test
    void safeBlockingShouldPass() {
        // ✅ 正确做法：使用 boundedElastic
        Mono<String> safeMono = Mono.fromCallable(() -> {
            Thread.sleep(100);
            return "success";
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());

        StepVerifier.create(safeMono)
                .expectNext("success")
                .verifyComplete();
    }
}