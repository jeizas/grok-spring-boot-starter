package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;

/**
 * Request body for {@code POST https://api.x.ai/v1/responses}.
 * {@code input} is either a string or a list of items (messages or {@code function_call_output} objects).
 */
public final class GrokResponseRequest {

    private final String model;
    private final Object input;
    private final String instructions;
    private final Double temperature;
    private final Double topP;
    private final Integer maxOutputTokens;
    private final Boolean stream;
    private final List<ResponseTool> tools;
    private final ResponsesToolChoice toolChoice;
    private final Boolean parallelToolCalls;
    private final ResponseText text;
    private final ReasoningOptions reasoning;
    private final String previousResponseId;
    private final String user;
    private final Boolean store;

    private GrokResponseRequest(Builder builder) {
        this.model = builder.model;
        this.input = builder.input;
        this.instructions = builder.instructions;
        this.temperature = builder.temperature;
        this.topP = builder.topP;
        this.maxOutputTokens = builder.maxOutputTokens;
        this.stream = builder.stream;
        this.tools = builder.tools == null ? null : List.copyOf(builder.tools);
        this.toolChoice = builder.toolChoice;
        this.parallelToolCalls = builder.parallelToolCalls;
        this.text = builder.text;
        this.reasoning = builder.reasoning;
        this.previousResponseId = builder.previousResponseId;
        this.user = builder.user;
        this.store = builder.store;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        Builder builder = new Builder()
                .model(model)
                .instructions(instructions)
                .temperature(temperature)
                .topP(topP)
                .maxOutputTokens(maxOutputTokens)
                .stream(stream)
                .tools(tools)
                .toolChoice(toolChoice)
                .parallelToolCalls(parallelToolCalls)
                .text(text)
                .reasoning(reasoning)
                .previousResponseId(previousResponseId)
                .user(user)
                .store(store);
        builder.input = input;
        return builder;
    }

    public GrokResponseRequest withStream(boolean enabled) {
        return toBuilder().stream(enabled).build();
    }

    public String getModel() {
        return model;
    }

    public Object getInput() {
        return input;
    }

    public String getInstructions() {
        return instructions;
    }

    public Double getTemperature() {
        return temperature;
    }

    public Double getTopP() {
        return topP;
    }

    public Integer getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public Boolean getStream() {
        return stream;
    }

    public List<ResponseTool> getTools() {
        return tools;
    }

    public ResponsesToolChoice getToolChoice() {
        return toolChoice;
    }

    public Boolean getParallelToolCalls() {
        return parallelToolCalls;
    }

    public ResponseText getText() {
        return text;
    }

    public ReasoningOptions getReasoning() {
        return reasoning;
    }

    public String getPreviousResponseId() {
        return previousResponseId;
    }

    public String getUser() {
        return user;
    }

    public Boolean getStore() {
        return store;
    }

    public static final class Builder {

        private String model;
        private Object input;
        private String instructions;
        private Double temperature;
        private Double topP;
        private Integer maxOutputTokens;
        private Boolean stream;
        private List<ResponseTool> tools;
        private ResponsesToolChoice toolChoice;
        private Boolean parallelToolCalls;
        private ResponseText text;
        private ReasoningOptions reasoning;
        private String previousResponseId;
        private String user;
        private Boolean store;

        public Builder model(String model) {
            this.model = model;
            return this;
        }

        /** A single user prompt. */
        public Builder input(String input) {
            this.input = input;
            return this;
        }

        /** A list of input items: role messages, or {@code function_call_output} maps. */
        public Builder input(List<?> input) {
            this.input = input == null ? null : List.copyOf(input);
            return this;
        }

        public Builder inputMessage(String role, String content) {
            if (role == null || role.isBlank()) {
                throw new IllegalArgumentException("role must not be blank");
            }
            if (content == null) {
                throw new IllegalArgumentException("content must not be null");
            }
            List<Object> items = mutableInput();
            items.add(new InputMessage(role, content));
            this.input = items;
            return this;
        }

        public Builder instructions(String instructions) {
            this.instructions = instructions;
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

        public Builder maxOutputTokens(Integer maxOutputTokens) {
            this.maxOutputTokens = maxOutputTokens;
            return this;
        }

        public Builder stream(Boolean stream) {
            this.stream = stream;
            return this;
        }

        public Builder tools(List<ResponseTool> tools) {
            this.tools = tools == null ? null : new ArrayList<>(tools);
            return this;
        }

        public Builder tool(ResponseTool tool) {
            if (tool == null) {
                throw new IllegalArgumentException("tool must not be null");
            }
            if (this.tools == null) {
                this.tools = new ArrayList<>();
            }
            this.tools.add(tool);
            return this;
        }

        public Builder toolChoice(ResponsesToolChoice toolChoice) {
            this.toolChoice = toolChoice;
            return this;
        }

        public Builder parallelToolCalls(Boolean parallelToolCalls) {
            this.parallelToolCalls = parallelToolCalls;
            return this;
        }

        public Builder text(ResponseText text) {
            this.text = text;
            return this;
        }

        public Builder reasoning(ReasoningOptions reasoning) {
            this.reasoning = reasoning;
            return this;
        }

        public Builder previousResponseId(String previousResponseId) {
            this.previousResponseId = previousResponseId;
            return this;
        }

        public Builder user(String user) {
            this.user = user;
            return this;
        }

        public Builder store(Boolean store) {
            this.store = store;
            return this;
        }

        public GrokResponseRequest build() {
            return new GrokResponseRequest(this);
        }

        @SuppressWarnings("unchecked")
        private List<Object> mutableInput() {
            if (this.input instanceof List<?> list) {
                return new ArrayList<>((List<Object>) list);
            }
            if (this.input != null) {
                throw new IllegalArgumentException("input is already set to a string; use input(List) to replace it");
            }
            return new ArrayList<>();
        }
    }

    /** Role message inside a Responses API {@code input} array. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InputMessage(String role, String content) {
    }
}
