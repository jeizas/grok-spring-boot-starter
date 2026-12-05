package io.github.jeizas.grok;

/**
 * One Server-Sent Event. {@code event} is the optional {@code event:} name. {@code data} joins
 * repeated {@code data:} lines with newlines, as the SSE specification requires.
 */
record SseFrame(String event, String data) {

    static SseFrame parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String event = null;
        StringBuilder data = null;
        for (String line : raw.split("\r?\n", -1)) {
            if (line.isEmpty() || line.startsWith(":")) {
                continue;
            }
            if (line.startsWith("data:")) {
                String value = stripPrefix(line, 5);
                if (data == null) {
                    data = new StringBuilder(value);
                } else {
                    data.append('\n').append(value);
                }
            } else if (line.startsWith("event:")) {
                event = stripPrefix(line, 6).trim();
            }
        }
        if (data == null) {
            return null;
        }
        return new SseFrame(event, data.toString());
    }

    private static String stripPrefix(String line, int prefixLength) {
        String value = line.substring(prefixLength);
        if (value.startsWith(" ")) {
            return value.substring(1);
        }
        return value;
    }
}
