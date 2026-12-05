package io.github.jeizas.grok.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ChatCompletionAccumulatorTest {

    @Test
    void mergesSplitToolCallFragmentsAndText() {
        ChatCompletionAccumulator accumulator = new ChatCompletionAccumulator();
        accumulator.add(chunk("The", null, null));
        accumulator.add(chunk(null, List.of(new ToolCall(null, "function",
                new ToolCall.FunctionCall("get_temperature", "{\"loca"), 0)), null));
        accumulator.add(chunk(null, List.of(new ToolCall("call_1", null,
                new ToolCall.FunctionCall(null, "tion\":\"SF\"}"), 0)), "tool_calls"));
        accumulator.add(chunk(" answer", null, null));

        assertThat(accumulator.content()).isEqualTo("The answer");
        assertThat(accumulator.finishReason()).isEqualTo("tool_calls");
        assertThat(accumulator.toolCalls()).hasSize(1);
        assertThat(accumulator.toolCalls().get(0).id()).isEqualTo("call_1");
        assertThat(accumulator.toolCalls().get(0).function().name()).isEqualTo("get_temperature");
        assertThat(accumulator.toolCalls().get(0).function().arguments()).isEqualTo("{\"location\":\"SF\"}");
    }

    private static ChatCompletionChunk chunk(String content, List<ToolCall> toolCalls, String finishReason) {
        return new ChatCompletionChunk(
                "1",
                "chat.completion.chunk",
                1L,
                "grok-4.7",
                List.of(new ChatCompletionChunk.Choice(0,
                        new ChatCompletionChunk.Delta("assistant", content, null, toolCalls, null),
                        finishReason)),
                null,
                null);
    }
}
