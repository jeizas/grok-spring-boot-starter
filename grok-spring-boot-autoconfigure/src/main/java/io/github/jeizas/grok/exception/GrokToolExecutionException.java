package io.github.jeizas.grok.exception;

/**
 * A local tool handler was missing, returned no id to correlate, or threw.
 */
public class GrokToolExecutionException extends GrokException {

    private final String toolName;

    public GrokToolExecutionException(String toolName, String message) {
        super(message);
        this.toolName = toolName;
    }

    public GrokToolExecutionException(String toolName, String message, Throwable cause) {
        super(message, cause);
        this.toolName = toolName;
    }

    public String getToolName() {
        return toolName;
    }
}
