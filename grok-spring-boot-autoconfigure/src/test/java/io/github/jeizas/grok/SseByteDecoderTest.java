package io.github.jeizas.grok;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.jeizas.grok.exception.GrokStreamException;

class SseByteDecoderTest {

    @Test
    void splitsOnBlankLineAndKeepsUtf8IntactAcrossChunks() {
        SseByteDecoder decoder = new SseByteDecoder(1024);
        byte[] payload = "data: {\"content\":\"你好\"}\n\ndata: [DONE]\n\n".getBytes(StandardCharsets.UTF_8);
        List<SseFrame> frames = new ArrayList<>();
        frames.addAll(decoder.append(new byte[] {payload[0], payload[1]}));
        assertThat(frames).isEmpty();
        frames.addAll(decoder.append(java.util.Arrays.copyOfRange(payload, 2, payload.length)));
        assertThat(frames).extracting(SseFrame::data).containsExactly("{\"content\":\"你好\"}", "[DONE]");
    }

    @Test
    void acceptsCrLfSeparatorsAndJoinsDataLines() {
        SseByteDecoder decoder = new SseByteDecoder(1024);
        String raw = "event: response.output_text.delta\r\ndata: hello\r\ndata: world\r\n\r\n";
        List<SseFrame> frames = decoder.append(raw.getBytes(StandardCharsets.UTF_8));
        assertThat(frames).hasSize(1);
        assertThat(frames.get(0).event()).isEqualTo("response.output_text.delta");
        assertThat(frames.get(0).data()).isEqualTo("hello\nworld");
    }

    @Test
    void flushEmitsATrailingFrame() {
        SseByteDecoder decoder = new SseByteDecoder(1024);
        assertThat(decoder.append("data: tail".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(decoder.flush()).extracting(SseFrame::data).containsExactly("tail");
    }

    @Test
    void rejectsFramesOverTheBufferLimit() {
        SseByteDecoder decoder = new SseByteDecoder(8);
        assertThatThrownBy(() -> decoder.append("data: too-long".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(GrokStreamException.class);
    }
}
