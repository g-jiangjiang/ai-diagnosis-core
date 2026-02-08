package com.jiangjiang.diagnosis;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GenHash {
    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String raw = "password";
        String hash = encoder.encode(raw);
        System.out.println("NEW_HASH_START");
        System.out.println(hash);
        System.out.println("NEW_HASH_END");
    }
}
