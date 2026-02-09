package com.jiangjiang.diagnosis.common.security;

import com.jiangjiang.diagnosis.domain.user.entity.UserToken;
import com.jiangjiang.diagnosis.domain.user.repository.UserTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SimpleTokenService {

    private final UserTokenRepository userTokenRepository;

    public Mono<String> generateToken(String userId) {
        String token = UUID.randomUUID().toString();
        UserToken userToken = new UserToken(token, userId, LocalDateTime.now());
        return userTokenRepository.save(userToken)
                .map(UserToken::getToken);
    }

    public Mono<Boolean> validateToken(String token) {
        return userTokenRepository.existsById(token);
    }

    public Mono<String> getUserId(String token) {
        return userTokenRepository.findById(token)
                .map(UserToken::getUserId);
    }

    public Mono<Void> invalidateToken(String token) {
        return userTokenRepository.deleteById(token);
    }
}
