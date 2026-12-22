package com.taskmailassist.service;

import java.util.regex.Pattern;

/** Restricts demo databases to a single H2 file directly inside the demo-only data directory. */
final class DemoDatabaseUrl {
    private static final Pattern URL = Pattern.compile("^jdbc:h2:file:\\./data/demo/[A-Za-z0-9][A-Za-z0-9_-]*;.*$");
    private DemoDatabaseUrl() {}

    static boolean isolated(String url) {
        return url != null && URL.matcher(url).matches();
    }
}
