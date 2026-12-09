package com.moodland.infrastructure.api;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

final class Urls {

    private static final Pattern VERSION = Pattern.compile("[A-Za-z0-9._+ -]{1,64}");

    private Urls() {
    }

    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static URI of(String url) {
        return URI.create(url);
    }

    /** Rejects anything that could alter a URL path (it comes from user selections). */
    static String safeVersion(String value) {
        if (value == null || !VERSION.matcher(value).matches()) {
            throw new IllegalArgumentException("Versión inválida: " + value);
        }
        return encode(value);
    }
}
