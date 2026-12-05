package io.github.jeizas.grok.tool;

import java.util.Map;
import java.util.function.Function;

import io.github.jeizas.grok.chat.Tool;
import io.github.jeizas.grok.responses.ResponseTool;

/**
 * A function the model may call. {@link #execute(String)} receives the raw JSON arguments
 * and returns the text sent back to the model, usually a JSON object.
 */
public interface GrokFunction {

    String name();

    String description();

    /** JSON Schema whose root is an object. The API rejects a scalar or array root. */
    Map<String, Object> parameters();

    String execute(String argumentsJson);

    default Tool toTool() {
        return Tool.function(name(), description(), parameters());
    }

    default ResponseTool toResponseTool() {
        return ResponseTool.function(name(), description(), parameters());
    }

    static GrokFunction of(String name, String description, Map<String, Object> parameters,
                           Function<String, String> executor) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("function name must not be blank");
        }
        if (parameters == null) {
            throw new IllegalArgumentException("parameters must not be null");
        }
        if (executor == null) {
            throw new IllegalArgumentException("executor must not be null");
        }
        return new GrokFunction() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return description == null ? "" : description;
            }

            @Override
            public Map<String, Object> parameters() {
                return parameters;
            }

            @Override
            public String execute(String argumentsJson) {
                return executor.apply(argumentsJson);
            }
        };
    }
}
