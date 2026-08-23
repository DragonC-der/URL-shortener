package com.urlshortener.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Base62EncoderTest {

    @Test
    void encode_zero_returnsFirstAlphabetChar() {
        assertEquals("0", Base62Encoder.encode(0));
    }

    @Test
    void encode_62_returnsTwoDigitCode() {
        // 62 in base62 = "10" (same logic as 10 in base10 being "10")
        assertEquals("10", Base62Encoder.encode(62));
    }

    @Test
    void roundTrip_decodeOfEncode_returnsOriginalId() {
        // Core invariant: decode(encode(id)) == id — if this breaks,
        // redirects would go to the wrong URL
        long id = 100_000L;
        assertEquals(id, Base62Encoder.decode(Base62Encoder.encode(id)));
    }

    @Test
    void decode_throwsOnInvalidCharacter() {
        assertThrows(IllegalArgumentException.class, () -> Base62Encoder.decode("ab!cd"));
    }
}
