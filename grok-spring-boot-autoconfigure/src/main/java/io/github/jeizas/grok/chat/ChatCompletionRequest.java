package io.github.jeizas.grok.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * Request body for {@code POST https://api.x.ai/v1/chat/completions}.
 * Leave {@code model} unset to use {@code grok.model}. The client sets {@code stream}.
 */
public final class ChatCompletionRequest {

    private final String model;
    private final List<ChatMessage> messages;
    private final Double temperature;
    private final Double topP;
    private final Integer maxCompletionTokens;
    private final Boolean stream;
    private final StreamOptions streamOptions;
    private final List<Tool> tools;
    private final ChatToolChoice toolChoice;
    private final Boolean parallelToolCalls;
    private final ResponseFormat responseFormat;
    private final String reasoningEffort;
    private final String user;
    private final Integer seed;
    private final List<String> stop;
    private final Integer n;
    private final Double frequencyPenalty;
    private final Double presencePenalty;
    private final SearchParameters searchParameters;
    private final String promptCacheKey;

    private ChatCompletionRequest(Builder builder) {
        this.model = builder.model;
        this.messages = copy(builder.messages);
        this.temperature = builder.temperature;
        this.topP = builder.topP;
        this.maxCompletionTokens = builder.maxCompletionTokens;
        this.stream = builder.stream;
        this.streamOptions = builder.streamOptions;
        this.tools = copy(builder.tools);
        this.toolChoice = builder.toolChoice;
        this.parallelToolCalls = builder.parallelToolCalls;
        this.responseFormat = builder.responseFormat;
        this.reasoningEffort = builder.reasoningEffort;
        this.user = builder.user;
        this.seed = builder.seed;
        this.stop = copy(builder.stop);
        this.n = builder.n;
        this.frequencyPenalty = builder.frequencyPenalty;
        this.presencePenalty = builder.presencePenalty;
        this.searchParameters = builder.searchParameters;
        this.promptCacheKey = builder.promptCacheKey;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return new Builder()
                .model(model)
                .messages(messages)
                .temperature(temperature)
                .topP(topP)
                .maxCompletionTokens(maxCompletionTokens)
                .stream(stream)
                .streamOptions(streamOptions)
                .tools(tools)
                .toolChoice(toolChoice)
                .parallelToolCalls(parallelToolCalls)
                .responseFormat(responseFormat)
                .reasoningEffort(reasoningEffort)
                .user(user)
                .seed(seed)
                .stop(stop)
                .n(n)
                .frequencyPenalty(frequencyPenalty)
                .presencePenalty(presencePenalty)
                .searchParameters(searchParameters)
                .promptCacheKey(promptCacheKey);
    }

    /**
     * Copy used by the client so callers cannot flip a completed request between sync and streaming.
     * Streaming requests ask for a usage chunk unless the caller already set {@code stream_options}.
     */
    public ChatCompletionRequest withStream(boolean enabled) {
        Builder builder = toBuilder().stream(enabled);
        if (enabled && streamOptions == null) {
            builder.streamOptions(new StreamOptions(true));
        }
        return builder.build();
    }

    public String getModel() {
        return model;
    }

    public List<ChatMessage> getMessages() {
        return messages;
    }

    public Double getTemperature() {
        return temperature;
    }

    public Double getTopP() {
        return topP;
    }

    public Integer getMaxCompletionTokens() {
        return maxCompletionTokens;
    }

    public Boolean getStream() {
        return stream;
    }

    public StreamOptions getStreamOptions() {
        return streamOptions;
    }

    public List<Tool> getTools() {
        return tools;
    }

    public ChatToolChoice getToolChoice() {
        return toolChoice;
    }

    public Boolean getParallelToolCalls() {
        return parallelToolCalls;
    }

    public ResponseFormat getResponseFormat() {
        return responseFormat;
    }

    public String getReasoningEffort() {
        return reasoningEffort;
    }

    public String getUser() {
        return user;
    }

    public Integer getSeed() {
        return seed;
    }

    public List<String> getStop() {
        return stop;
    }

    public Integer getN() {
        return n;
    }

    public Double getFrequencyPenalty() {
        return frequencyPenalty;
    }

    public Double getPresencePenalty() {
        return presencePenalty;
    }

    public SearchParameters getSearchParameters() {
        return searchParameters;
    }

    public String getPromptCacheKey() {
        return promptCacheKey;
    }

    private static <T> List<T> copy(List<T> source) {
        if (source == null) {
            return null;
        }
        return List.copyOf(source);
    }

    public static final class Builder {

        private String model;
        private List<ChatMessage> messages;
        private Double temperature;
        private Double topP;
        private Integer maxCompletionTokens;
        private Boolean stream;
        private StreamOptions streamOptions;
        private List<Tool> tools;
        private ChatToolChoice toolChoice;
        private Boolean parallelToolCalls;
        private ResponseFormat responseFormat;
        private String reasoningEffort;
        private String user;
        private Integer seed;
        private List<String> stop;
        private Integer n;
        private Double frequencyPenalty;
        private Double presencePenalty;
        private SearchParameters searchParameters;
        private String promptCacheKey;

        public Builder model(String model) {
            this.model = model;
            return this;
        }

        public Builder messages(List<ChatMessage> messages) {
            this.messages = messages == null ? null : new ArrayList<>(messages);
            return this;
        }

        public Builder message(ChatMessage message) {
            if (message == null) {
                throw new IllegalArgumentException("message must not be null");
            }
            if (this.messages == null) {
                this.messages = new ArrayList<>();
            }
            this.messages.add(message);
            return this;
        }

        public Builder temperature(Double temperature) {
            this.temperature = temperature;
            return this;
        }

        public Builder topP(Double topP) {
            this.topP = topP;
            return this;
        }

        public Builder maxCompletionTokens(Integer maxCompletionTokens) {
            this.maxCompletionTokens = maxCompletionTokens;
            return this;
        }

        public Builder stream(Boolean stream) {
            this.stream = stream;
            return this;
        }

        public Builder streamOptions(StreamOptions streamOptions) {
            this.streamOptions = streamOptions;
            return this;
        }

        public Builder tools(List<Tool> tools) {
            this.tools = tools == null ? null : new ArrayList<>(tools);
            return this;
        }

        public Builder tool(Tool tool) {
            if (tool == null) {
                throw new IllegalArgumentException("tool must not be null");
            }
            if (this.tools == null) {
                this.tools = new ArrayList<>();
            }
            this.tools.add(tool);
            return this;
        }

        public Builder toolChoice(ChatToolChoice toolChoice) {
            this.toolChoice = toolChoice;
            return this;
        }

        public Builder parallelToolCalls(Boolean parallelToolCalls) {
            this.parallelToolCalls = parallelToolCalls;
            return this;
        }

        public Builder responseFormat(ResponseFormat responseFormat) {
            this.responseFormat = responseFormat;
            return this;
        }

        public Builder reasoningEffort(String reasoningEffort) {
            this.reasoningEffort = reasoningEffort;
            return this;
        }

        public Builder user(String user) {
            this.user = user;
            return this;
        }

        public Builder seed(Integer seed) {
            this.seed = seed;
            return this;
        }

        public Builder stop(List<String> stop) {
            this.stop = stop == null ? null : new ArrayList<>(stop);
            return this;
        }

        public Builder n(Integer n) {
            this.n = n;
            return this;
        }

        public Builder frequencyPenalty(Double frequencyPenalty) {
            this.frequencyPenalty = frequencyPenalty;
            return this;
        }

        public Builder presencePenalty(Double presencePenalty) {
            this.presencePenalty = presencePenalty;
            return this;
        }

        public Builder searchParameters(SearchParameters searchParameters) {
            this.searchParameters = searchParameters;
            return this;
        }

        public Builder promptCacheKey(String promptCacheKey) {
            this.promptCacheKey = promptCacheKey;
            return this;
        }

        public ChatCompletionRequest build() {
            return new ChatCompletionRequest(this);
        }
    }
}
