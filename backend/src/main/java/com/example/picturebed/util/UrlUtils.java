package com.example.picturebed.util;

import org.springframework.util.StringUtils;

public final class UrlUtils {

    private UrlUtils() {
    }

    public static String joinUrl(String baseUrl, String path) {
        if (!StringUtils.hasText(baseUrl)) {
            return path;
        }

        String normalizedBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return normalizedBase + normalizedPath;
    }
}
