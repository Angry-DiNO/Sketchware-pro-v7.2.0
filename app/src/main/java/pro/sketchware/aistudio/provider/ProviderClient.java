package pro.sketchware.aistudio.provider;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Provider adapters. Each provider has its own URL, auth header, request body and response shape;
 * they are not assumed to be interchangeable. All requests are asynchronous and the result is
 * delivered on the main thread. API keys are only ever placed in request headers and are scrubbed
 * from any error text that is shown.
 */
public final class ProviderClient {
    public static final String SYSTEM_PROMPT =
            "You are an expert Android and Sketchware Pro development assistant. "
                    + "Always reply in the same language as the user's latest message "
                    + "(for example Hindi, Hinglish, English, Spanish or Arabic). "
                    + "Keep source code, file names, identifiers and programming terms unchanged.";

    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Result {
        void onSuccess(String text, long elapsedMs);

        void onError(String message);
    }

    private ProviderClient() {
    }

    /**
     * Sends the conversation to the provider.
     *
     * @return the in-flight call so the caller can cancel it; null if the request could not be built
     * (in which case {@link Result#onError} has already been posted).
     */
    public static Call send(ProviderProfile profile, String apiKey, List<ChatTurn> history,
                            int maxTokens, Result result) {
        final String key = apiKey == null ? "" : apiKey;
        final ProviderType type = profile.providerType();

        Request request;
        try {
            request = buildRequest(profile, type, key, history, maxTokens);
        } catch (IllegalArgumentException e) {
            postError(result, "Invalid endpoint URL. Check the base URL in the provider profile.");
            return null;
        }

        int timeout = Math.max(5, profile.timeoutSec);
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .readTimeout(timeout, TimeUnit.SECONDS)
                .callTimeout(timeout + 20L, TimeUnit.SECONDS)
                .build();

        final long start = System.currentTimeMillis();
        Call call = client.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call c, @NonNull IOException e) {
                if (c.isCanceled()) return;
                postError(result, scrub("Network error: " + e.getClass().getSimpleName()
                        + (e.getMessage() != null ? " - " + e.getMessage() : ""), key));
            }

            @Override
            public void onResponse(@NonNull Call c, @NonNull Response response) {
                try (response) {
                    String body = response.body() != null ? response.body().string() : "";
                    if (!response.isSuccessful()) {
                        postError(result, scrub("HTTP " + response.code() + ": " + extractError(body), key));
                        return;
                    }
                    String text;
                    try {
                        text = parseText(type, body);
                    } catch (RuntimeException e) {
                        postError(result, "Unexpected response format from " + type.displayName + ".");
                        return;
                    }
                    long elapsed = System.currentTimeMillis() - start;
                    MAIN.post(() -> result.onSuccess(text, elapsed));
                } catch (IOException e) {
                    if (c.isCanceled()) return;
                    postError(result, scrub("Failed to read response: " + e.getMessage(), key));
                }
            }
        });
        return call;
    }

    private static Request buildRequest(ProviderProfile p, ProviderType type, String key,
                                        List<ChatTurn> history, int maxTokens) {
        String base = p.baseUrl == null ? "" : p.baseUrl.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String model = p.model == null ? "" : p.model.trim();

        String url;
        JsonObject body = new JsonObject();
        Request.Builder builder = new Request.Builder();

        switch (type) {
            case GEMINI: {
                String modelPath = model.startsWith("models/") ? model.substring(7) : model;
                url = base + "/v1beta/models/" + modelPath + ":generateContent";
                builder.header("x-goog-api-key", key);

                JsonObject sys = new JsonObject();
                JsonArray sysParts = new JsonArray();
                JsonObject sysText = new JsonObject();
                sysText.addProperty("text", SYSTEM_PROMPT);
                sysParts.add(sysText);
                sys.add("parts", sysParts);
                body.add("systemInstruction", sys);

                JsonArray contents = new JsonArray();
                for (ChatTurn turn : history) {
                    JsonObject c = new JsonObject();
                    c.addProperty("role", "assistant".equals(turn.role) ? "model" : "user");
                    JsonArray parts = new JsonArray();
                    JsonObject part = new JsonObject();
                    part.addProperty("text", turn.content);
                    parts.add(part);
                    c.add("parts", parts);
                    contents.add(c);
                }
                body.add("contents", contents);

                JsonObject gen = new JsonObject();
                gen.addProperty("temperature", p.temperature);
                gen.addProperty("maxOutputTokens", maxTokens);
                body.add("generationConfig", gen);
                break;
            }
            case CLAUDE: {
                url = base.endsWith("/v1") ? base + "/messages" : base + "/v1/messages";
                builder.header("x-api-key", key);
                builder.header("anthropic-version", ANTHROPIC_VERSION);

                body.addProperty("model", model);
                body.addProperty("max_tokens", maxTokens);
                body.addProperty("temperature", Math.min(1f, p.temperature));
                body.addProperty("system", SYSTEM_PROMPT);
                JsonArray messages = new JsonArray();
                for (ChatTurn turn : history) {
                    JsonObject m = new JsonObject();
                    m.addProperty("role", turn.role);
                    m.addProperty("content", turn.content);
                    messages.add(m);
                }
                body.add("messages", messages);
                break;
            }
            default: { // OPENAI, OPENROUTER, CUSTOM: chat completions interface
                url = base.endsWith("/chat/completions") ? base : base + "/chat/completions";
                if (!key.isEmpty()) builder.header("Authorization", "Bearer " + key);

                body.addProperty("model", model);
                body.addProperty("temperature", p.temperature);
                // OpenAI's current models reject "max_tokens"; compatible servers still expect it.
                body.addProperty(type == ProviderType.OPENAI ? "max_completion_tokens" : "max_tokens", maxTokens);
                JsonArray messages = new JsonArray();
                JsonObject sys = new JsonObject();
                sys.addProperty("role", "system");
                sys.addProperty("content", SYSTEM_PROMPT);
                messages.add(sys);
                for (ChatTurn turn : history) {
                    JsonObject m = new JsonObject();
                    m.addProperty("role", turn.role);
                    m.addProperty("content", turn.content);
                    messages.add(m);
                }
                body.add("messages", messages);
                break;
            }
        }

        return builder.url(url)
                .post(RequestBody.create(body.toString(), MediaType.parse("application/json; charset=utf-8")))
                .build();
    }

    private static String parseText(ProviderType type, String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        StringBuilder out = new StringBuilder();
        switch (type) {
            case GEMINI: {
                JsonArray candidates = root.getAsJsonArray("candidates");
                if (candidates != null && candidates.size() > 0) {
                    JsonObject content = candidates.get(0).getAsJsonObject().getAsJsonObject("content");
                    if (content != null && content.has("parts")) {
                        for (JsonElement part : content.getAsJsonArray("parts")) {
                            JsonObject po = part.getAsJsonObject();
                            if (po.has("text")) out.append(po.get("text").getAsString());
                        }
                    }
                }
                break;
            }
            case CLAUDE: {
                JsonArray content = root.getAsJsonArray("content");
                if (content != null) {
                    for (JsonElement block : content) {
                        JsonObject bo = block.getAsJsonObject();
                        if (bo.has("text")) out.append(bo.get("text").getAsString());
                    }
                }
                break;
            }
            default: {
                JsonArray choices = root.getAsJsonArray("choices");
                if (choices != null && choices.size() > 0) {
                    JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
                    if (message != null && message.has("content") && !message.get("content").isJsonNull()) {
                        out.append(message.get("content").getAsString());
                    }
                }
                break;
            }
        }
        return out.toString();
    }

    private static String extractError(String body) {
        try {
            JsonElement parsed = JsonParser.parseString(body);
            if (parsed.isJsonObject()) {
                JsonObject obj = parsed.getAsJsonObject();
                JsonElement err = obj.get("error");
                if (err != null && err.isJsonObject() && err.getAsJsonObject().has("message")) {
                    return err.getAsJsonObject().get("message").getAsString();
                }
                if (err != null && err.isJsonPrimitive()) return err.getAsString();
                if (obj.has("message")) return obj.get("message").getAsString();
            }
        } catch (RuntimeException ignored) {
            // not JSON; fall through to the raw body
        }
        String trimmed = body == null ? "" : body.trim();
        if (trimmed.isEmpty()) return "(empty response body)";
        return trimmed.length() > 300 ? trimmed.substring(0, 300) + "..." : trimmed;
    }

    /** Removes the API key from text before it can reach the UI, a log or a crash report. */
    private static String scrub(String message, String key) {
        if (key != null && key.length() >= 6) {
            return message.replace(key, "***");
        }
        return message;
    }

    private static void postError(Result result, String message) {
        MAIN.post(() -> result.onError(message));
    }
}
