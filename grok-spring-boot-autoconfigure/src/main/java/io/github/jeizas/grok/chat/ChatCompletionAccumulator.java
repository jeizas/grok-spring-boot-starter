package io.github.jeizas.grok.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * Joins streaming chunks into the text, reasoning trace, and tool calls seen so far.
 * Tool-call fragments are merged by {@code index}. xAI currently returns each function call
 * whole in a single chunk; merging still accepts the split shape used by other OpenAI-compatible servers.
 */
public final class ChatCompletionAccumulator {

    private final StringBuilder content = new StringBuilder();
    private final StringBuilder reasoning = new StringBuilder();
    private final TreeMap<Integer, MutableToolCall> toolCalls = new TreeMap<>();
    private String id;
    private String model;
    private String finishReason;
    private Usage usage;

    public void add(ChatCompletionChunk chunk) {
        if (chunk == null) {
            return;
        }
        if (chunk.id() != null) {
            id = chunk.id();
        }
        if (chunk.model() != null) {
            model = chunk.model();
        }
        if (chunk.usage() != null) {
            usage = chunk.usage();
        }
        if (chunk.finishReason() != null) {
            finishReason = chunk.finishReason();
        }
        ChatCompletionChunk.Delta delta = chunk.firstDelta();
        if (delta == null) {
            return;
        }
        if (delta.content() != null) {
            content.append(delta.content());
        }
        if (delta.reasoningContent() != null) {
            reasoning.append(delta.reasoningContent());
        }
        if (delta.toolCalls() != null) {
            for (int i = 0; i < delta.toolCalls().size(); i++) {
                ToolCall call = delta.toolCalls().get(i);
                int index = call.index() != null ? call.index() : i;
                toolCalls.computeIfAbsent(index, ignored -> new MutableToolCall()).merge(call);
            }
        }
    }

    public String id() {
        return id;
    }

    public String model() {
        return model;
    }

    public String content() {
        return content.toString();
    }

    public String reasoning() {
        return reasoning.toString();
    }

    public String finishReason() {
        return finishReason;
    }

    public Usage usage() {
        return usage;
    }

    public List<ToolCall> toolCalls() {
        List<ToolCall> calls = new ArrayList<>();
        for (MutableToolCall call : toolCalls.values()) {
            calls.add(call.toToolCall());
        }
        return List.copyOf(calls);
    }

    private static final class MutableToolCall {
        private String id;
        private String type;
        private String name;
        private final StringBuilder arguments = new StringBuilder();
        private Integer index;

        private void merge(ToolCall call) {
            if (call.id() != null && !call.id().isBlank()) {
                id = call.id();
            }
            if (call.type() != null) {
                type = call.type();
            }
            if (call.index() != null) {
                index = call.index();
            }
            if (call.function() != null) {
                if (call.function().name() != null && !call.function().name().isBlank()) {
                    name = call.function().name();
                }
                if (call.function().arguments() != null) {
                    arguments.append(call.function().arguments());
                }
            }
        }

        private ToolCall toToolCall() {
            return new ToolCall(id, type == null ? "function" : type,
                    new ToolCall.FunctionCall(name, arguments.toString()), index);
        }
    }
}
