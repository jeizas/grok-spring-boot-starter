package io.github.jeizas.grok.example;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import io.github.jeizas.grok.GrokClient;
import io.github.jeizas.grok.chat.ChatCompletion;
import io.github.jeizas.grok.chat.ChatCompletionRequest;
import io.github.jeizas.grok.chat.ChatMessage;
import io.github.jeizas.grok.exception.GrokApiException;

@RestController
public class ChatController {

    private final GrokClient grokClient;
    private final Executor streamExecutor;

    public ChatController(GrokClient grokClient, @Qualifier("grokStreamExecutor") Executor streamExecutor) {
        this.grokClient = grokClient;
        this.streamExecutor = streamExecutor;
    }

    @PostMapping("/api/chat")
    public ChatHttpResponse chat(@RequestBody ChatHttpRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message is required");
        }
        ChatCompletion completion = grokClient.chat(ChatCompletionRequest.builder()
                .message(ChatMessage.system("You are Grok, a helpful assistant."))
                .message(ChatMessage.user(request.message()))
                .build());
        Integer totalTokens = completion.usage() == null ? null : completion.usage().totalTokens();
        return new ChatHttpResponse(
                completion.id(),
                completion.model(),
                completion.content(),
                completion.finishReason(),
                totalTokens);
    }

    @GetMapping(path = "/api/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("message") String message) {
        if (message == null || message.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message is required");
        }
        SseEmitter emitter = new SseEmitter(0L);
        streamExecutor.execute(() -> {
            try {
                grokClient.stream(ChatCompletionRequest.builder()
                        .message(ChatMessage.user(message))
                        .build(), chunk -> {
                    String delta = chunk.deltaContent();
                    if (delta != null && !delta.isEmpty()) {
                        try {
                            emitter.send(SseEmitter.event().name("delta").data(delta));
                        } catch (IOException ex) {
                            throw new IllegalStateException(ex);
                        }
                    }
                });
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (Exception ex) {
                emitter.completeWithError(ex);
            }
        });
        return emitter;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> badRequest(ResponseStatusException ex) {
        String reason = ex.getReason() == null ? "request failed" : ex.getReason();
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", reason));
    }

    @ExceptionHandler(GrokApiException.class)
    public ResponseEntity<Map<String, Object>> upstream(GrokApiException ex) {
        HttpStatus status = ex.getStatusCode() == 429 ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status).body(Map.of(
                "error", ex.getMessage(),
                "upstreamStatus", ex.getStatusCode()));
    }

    public record ChatHttpRequest(String message) {
    }

    public record ChatHttpResponse(String id, String model, String content, String finishReason, Integer totalTokens) {
    }
}
