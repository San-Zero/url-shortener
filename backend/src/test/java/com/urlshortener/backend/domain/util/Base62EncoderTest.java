package com.urlshortener.backend.domain.util;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class Base62EncoderTest {

    @Test
    void encode_shouldReturnB_whenIdIs1() {
        assertEquals("b", Base62Encoder.encode(1));
    }

    @Test
    void encode_shouldReturnLastChar_whenIdIs61() {
        assertEquals("9", Base62Encoder.encode(61));
    }

    @Test
    void encode_shouldHandleCarry_whenIdIs62() {
        assertEquals("ba", Base62Encoder.encode(62));
    }

    @Test
    void encode_shouldThrow_whenIdIs0() {
        assertThrows(IllegalArgumentException.class, () -> Base62Encoder.encode(0));
    }

    @Test
    void encode_shouldThrow_whenIdIsNegative() {
        assertThrows(IllegalArgumentException.class, () -> Base62Encoder.encode(-1));
    }

    @Test
    void encode_shouldNotThrow_whenIdIsMaxLong() {
        String result = assertDoesNotThrow(() -> Base62Encoder.encode(Long.MAX_VALUE));

        assertThat(result).isNotBlank();

        assertThat(result).matches("[a-zA-Z0-9]+");
    }
}
