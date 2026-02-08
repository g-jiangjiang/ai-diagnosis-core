package com.jiangjiang.diagnosis;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordTest {

    @Test
    public void testHash() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String raw = "password";
        String hash = "$2a$10$PrI5Gk9L.tSZiW9FXhTS8O8Mz9E97k2FZbFvGffaSsiT0lB.eTKLy";
        if (encoder.matches(raw, hash)) {
            System.out.println("___MATCHES___");
        } else {
            System.out.println("___NO_MATCH___");
            System.out.println("Expected: " + encoder.encode(raw));
        }
    }
}
