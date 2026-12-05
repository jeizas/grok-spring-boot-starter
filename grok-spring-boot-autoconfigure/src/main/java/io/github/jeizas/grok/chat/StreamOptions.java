package io.github.jeizas.grok.chat;

/**
 * {@code stream_options} on a streaming chat completion.
 * {@code includeUsage=true} asks for a final chunk that carries token usage before {@code data: [DONE]}.
 */
public record StreamOptions(Boolean includeUsage) {
}
