package pro.sketchware.aistudio.provider;

/** Supported AI providers together with their default endpoint and model. */
public enum ProviderType {
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com", "gemini-2.5-flash", true),
    OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4.1-mini", true),
    CLAUDE("Anthropic Claude", "https://api.anthropic.com", "claude-sonnet-5-5", true),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "google/gemini-2.5-flash", true),
    CUSTOM("Custom (OpenAI-compatible)", "", "", false);

    public final String displayName;
    public final String defaultBaseUrl;
    public final String defaultModel;
    /** Whether an API key is mandatory. Custom/local servers may run without one. */
    public final boolean keyRequired;

    ProviderType(String displayName, String defaultBaseUrl, String defaultModel, boolean keyRequired) {
        this.displayName = displayName;
        this.defaultBaseUrl = defaultBaseUrl;
        this.defaultModel = defaultModel;
        this.keyRequired = keyRequired;
    }

    public static ProviderType fromName(String name) {
        for (ProviderType type : values()) {
            if (type.name().equals(name)) return type;
        }
        return CUSTOM;
    }
}
