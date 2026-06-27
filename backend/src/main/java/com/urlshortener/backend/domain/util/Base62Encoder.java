package com.urlshortener.backend.domain.util;

public class Base62Encoder {
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int BASE = ALPHABET.length();

    private Base62Encoder() {
    }

    /**
     * Encodes a positive database ID into a Base62 short code.
     *
     * @param id the auto-incremented database ID (must be > 0)
     * @return a Base62-encoded short code string
     * @throws IllegalArgumentException if id is zero or negative
     */
    public static String encode(long id) {
        if (id <= 0)
            throw new IllegalArgumentException("id must be positive");

        StringBuilder sb = new StringBuilder();
        while (id > 0) {
            sb.append(ALPHABET.charAt((int) (id % BASE)));
            id /= BASE;
        }
        return sb.reverse().toString();
    }
}
