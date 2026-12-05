package io.github.jeizas.grok.example;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import io.github.jeizas.grok.GrokClient;
import io.github.jeizas.grok.chat.ChatCompletion;
import io.github.jeizas.grok.chat.ChatCompletionChunk;
import io.github.jeizas.grok.chat.ChatCompletionRequest;
import io.github.jeizas.grok.chat.ChatMessage;
import io.github.jeizas.grok.chat.Usage;
import io.github.jeizas.grok.exception.GrokApiException;

@WebMvcTest(ChatController.class)
@Import(ExampleConfiguration.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GrokClient grokClient;

    @Test
    void chatReturnsTheCompletion() throws Exception {
        when(grokClient.chat(any(ChatCompletionRequest.class))).thenReturn(new ChatCompletion(
                "chatcmpl-1",
                "chat.completion",
                1L,
                "grok-4.7",
                List.of(new ChatCompletion.Choice(0, ChatMessage.assistant("2 + 2 equals 4."), "stop")),
                new Usage(10, 5, 15, null, null, null, null),
                null,
                null,
                null));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is 2 + 2?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("2 + 2 equals 4."))
                .andExpect(jsonPath("$.model").value("grok-4.7"))
                .andExpect(jsonPath("$.finishReason").value("stop"))
                .andExpect(jsonPath("$.totalTokens").value(15));
    }

    @Test
    void blankMessageIsRejected() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("message is required"));
    }

    @Test
    void upstreamFailureBecomesBadGateway() throws Exception {
        when(grokClient.chat(any(ChatCompletionRequest.class)))
                .thenThrow(new GrokApiException(500, "HTTP 500 from xAI: unavailable", null, null, null, null));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hi\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.upstreamStatus").value(500));
    }

    @Test
    void streamEmitsDeltas() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            started.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("stream test was not released");
            }
            @SuppressWarnings("unchecked")
            Consumer<ChatCompletionChunk> consumer = invocation.getArgument(1);
            consumer.accept(chunk("Hello"));
            consumer.accept(chunk(" world"));
            return null;
        }).when(grokClient).stream(any(ChatCompletionRequest.class), any());

        MvcResult result = mockMvc.perform(get("/api/chat/stream").param("message", "Hi"))
                .andExpect(request().asyncStarted())
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        release.countDown();
        result.getAsyncResult(5_000);

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("Hello"),
                        org.hamcrest.Matchers.containsString("world"),
                        org.hamcrest.Matchers.containsString("[DONE]"))));
    }

    private static ChatCompletionChunk chunk(String text) {
        return new ChatCompletionChunk(
                "1",
                "chat.completion.chunk",
                1L,
                "grok-4.7",
                List.of(new ChatCompletionChunk.Choice(
                        0,
                        new ChatCompletionChunk.Delta("assistant", text, null, null, null),
                        null)),
                null,
                null);
    }
}
