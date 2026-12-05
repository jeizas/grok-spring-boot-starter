package io.github.jeizas.grok;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.jeizas.grok.exception.GrokStreamException;

/**
 * Incremental SSE decoder. Frames are split on a blank line ({@code \n\n} or {@code \r\n\r\n})
 * before they are decoded as UTF-8, so a multibyte character is never cut in half.
 */
final class SseByteDecoder {

    private final int maxBytes;
    private byte[] pending = new byte[0];

    SseByteDecoder(int maxBytes) {
        if (maxBytes <= 0) {
            throw new IllegalArgumentException("maxBytes must be positive");
        }
        this.maxBytes = maxBytes;
    }

    List<SseFrame> append(byte[] incoming) {
        if (incoming == null || incoming.length == 0) {
            return List.of();
        }
        if ((long) pending.length + incoming.length > maxBytes) {
            throw new GrokStreamException("An SSE frame exceeded " + maxBytes + " bytes");
        }
        pending = concat(pending, incoming);
        List<SseFrame> frames = new ArrayList<>();
        while (true) {
            int separator = indexOfSeparator(pending);
            if (separator < 0) {
                break;
            }
            int separatorLength = pending[separator] == '\r' ? 4 : 2;
            String raw = new String(pending, 0, separator, StandardCharsets.UTF_8);
            pending = Arrays.copyOfRange(pending, separator + separatorLength, pending.length);
            SseFrame frame = SseFrame.parse(raw);
            if (frame != null) {
                frames.add(frame);
            }
        }
        return frames;
    }

    List<SseFrame> flush() {
        if (pending.length == 0) {
            return List.of();
        }
        String raw = new String(pending, StandardCharsets.UTF_8);
        pending = new byte[0];
        if (raw.isBlank()) {
            return List.of();
        }
        SseFrame frame = SseFrame.parse(raw);
        return frame == null ? List.of() : List.of(frame);
    }

    private static int indexOfSeparator(byte[] buf) {
        for (int i = 0; i < buf.length - 1; i++) {
            if (buf[i] == '\r' && i + 3 < buf.length
                    && buf[i + 1] == '\n' && buf[i + 2] == '\r' && buf[i + 3] == '\n') {
                return i;
            }
            if (buf[i] == '\n' && buf[i + 1] == '\n') {
                return i;
            }
        }
        return -1;
    }

    private static byte[] concat(byte[] left, byte[] right) {
        byte[] joined = Arrays.copyOf(left, left.length + right.length);
        System.arraycopy(right, 0, joined, left.length, right.length);
        return joined;
    }
}
