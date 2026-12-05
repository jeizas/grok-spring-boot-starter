package io.github.jeizas.grok;

/**
 * Model ids documented by xAI. Aliases such as {@code grok-4.7} track the current release;
 * pin a dated snapshot only when a workflow requires a frozen model.
 *
 * @see <a href="https://docs.x.ai/developers/models">Models</a>
 */
public final class GrokModels {

    /** Recommended model for chat, code, and tool use. */
    public static final String GROK_4_7 = "grok-4.7";

    public static final String GROK_4_6 = "grok-4.6";

    public static final String GROK_4_5 = "grok-4.5";

    public static final String GROK_4_3 = "grok-4.3";

    public static final String DEFAULT = GROK_4_7;

    /** API root used when {@code grok.base-url} is left unset. */
    public static final String DEFAULT_BASE_URL = "https://api.x.ai/v1";

    private GrokModels() {
    }
}
