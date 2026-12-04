package pro.sketchware.aistudio.provider;

/**
 * A saved model profile. The API key is deliberately NOT part of this class: it lives encrypted in
 * {@link pro.sketchware.aistudio.security.SecureKeyStore}, so profiles can be serialised, logged
 * or exported without leaking secrets.
 */
public class ProviderProfile {
    public String id;
    public String name;
    public String type = ProviderType.OPENAI.name();
    public String baseUrl = "";
    public String model = "";
    public float temperature = 0.7f;
    public int maxTokens = 4096;
    public int timeoutSec = 60;

    public ProviderType providerType() {
        return ProviderType.fromName(type);
    }

    public String summary() {
        return providerType().displayName + " · " + model;
    }
}
