package com.example.shortlink.manager;

import com.example.shortlink.util.Base62;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * 短码 = Base62(ID) + 3 位随机字符，避免短码被顺序遍历。
 */
@Component
@RequiredArgsConstructor
public class ShortCodeGenerator {

    private static final char[] ALPHABET =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();
    private static final int RANDOM_LENGTH = 3;

    private final SegmentIdGenerator segmentIdGenerator;
    private final SecureRandom random = new SecureRandom();

    public String next() {
        long id = segmentIdGenerator.nextId();
        StringBuilder sb = new StringBuilder(Base62.encode(id));
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
