package com.linkpulse.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Makes random Base62 codes such as "aZ3kP9x". 62^7 is about 3.5 trillion possible codes. */
@Component
public class CodeGenerator {

    public static final int DEFAULT_LENGTH = 7;
    private static final String ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    private final SecureRandom random = new SecureRandom();

    public String next() {
        return next(DEFAULT_LENGTH);
    }

    public String next(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
