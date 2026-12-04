
package com.e_commerce.eCommerce.util;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class Base64Util {

    private Base64Util() {
    }
    public static String encode(String value) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Value cannot be null or empty"
            );
        }

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                        value.getBytes(StandardCharsets.UTF_8)
                );
    }

    // Decode String
    public static String decode(String encodedValue) {

        if (encodedValue == null || encodedValue.isBlank()) {
            throw new IllegalArgumentException(
                    "Encoded value cannot be null or empty"
            );
        }

        try {

            byte[] decodedBytes =
                    Base64.getUrlDecoder().decode(encodedValue);

            return new String(
                    decodedBytes,
                    StandardCharsets.UTF_8
            );

        } catch (IllegalArgumentException e) {

            throw new IllegalArgumentException(
                    "Invalid encoded value", e
            );
        }
    }
}
