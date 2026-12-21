package com.vayurathaEcom.vayuecom.util;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Reads an enum value sent in a request body; a missing or wrong value is a 400, not a 500. */
public final class EnumParams {

    private EnumParams() {
    }

    public static <E extends Enum<E>> E require(Class<E> type, String raw, String field) {
        if (raw != null && !raw.isBlank()) {
            String value = raw.trim().toUpperCase(Locale.ROOT);
            for (E e : type.getEnumConstants()) {
                if (e.name().equals(value)) return e;
            }
        }
        String allowed = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please send a valid " + field + ": " + allowed);
    }
}
