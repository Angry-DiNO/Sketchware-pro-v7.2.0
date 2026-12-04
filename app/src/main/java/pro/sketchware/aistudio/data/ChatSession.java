package pro.sketchware.aistudio.data;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import pro.sketchware.R;
import pro.sketchware.aistudio.provider.ChatTurn;
import pro.sketchware.aistudio.provider.ProviderClient;
import pro.sketchware.aistudio.provider.ProviderProfile;

/**
 * Holds the current conversation and the in-flight request. It is a process-wide singleton so that
 * a running request and its history survive screen rotation; UI components attach a
 * {@link Listener} while visible. (Persistent multi-chat storage is a later phase.)
 */
public final class ChatSession {
    public static final class Message {
        public final String role; // "user" or "assistant"
        public final String text;
        public final boolean error;

        Message(String role, String text, boolean error) {
            this.role = role;
            this.text = text;
            this.error = error;
        }
    }

    public interface Listener {
        void onSessionChanged();
    }

    private static final ChatSession INSTANCE = new ChatSession();

    public static ChatSession get() {
        return INSTANCE;
    }

    private final List<Message> messages = new ArrayList<>();
    private Listener listener;
    private Call pending;
    private boolean busy;
    private int generation;

    private ChatSession() {
    }

    public List<Message> messages() {
        return messages;
    }

    public boolean isBusy() {
        return busy;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    private void notifyChanged() {
        if (listener != null) listener.onSessionChanged();
    }

    public void send(Context context, String userText) {
        if (busy) return;
        Context app = context.getApplicationContext();
        messages.add(new Message("user", userText, false));

        ProfileRepository repo = new ProfileRepository(app);
        ProviderProfile profile = repo.getActive();
        if (profile == null) {
            messages.add(new Message("assistant", app.getString(R.string.ai_chat_no_active_profile), true));
            notifyChanged();
            return;
        }
        String key = repo.keys().get(profile.id);
        if (key == null && profile.providerType().keyRequired) {
            messages.add(new Message("assistant", app.getString(R.string.ai_chat_no_key), true));
            notifyChanged();
            return;
        }

        List<ChatTurn> history = new ArrayList<>();
        for (Message m : messages) {
            if (!m.error) history.add(new ChatTurn(m.role, m.text));
        }

        busy = true;
        final int myGeneration = ++generation;
        pending = ProviderClient.send(profile, key, history, profile.maxTokens, new ProviderClient.Result() {
            @Override
            public void onSuccess(String text, long elapsedMs) {
                if (myGeneration != generation) return;
                finish(text.isEmpty()
                        ? new Message("assistant", app.getString(R.string.ai_chat_empty_response), true)
                        : new Message("assistant", text, false));
            }

            @Override
            public void onError(String message) {
                if (myGeneration != generation) return;
                finish(new Message("assistant", message, true));
            }
        });
        if (pending == null && busy && myGeneration == generation) {
            // buildRequest failed: onError has been posted to the main thread and will finish().
            notifyChanged();
            return;
        }
        notifyChanged();
    }

    private void finish(Message message) {
        messages.add(message);
        busy = false;
        pending = null;
        notifyChanged();
    }

    /** Cancels the running request, if any. */
    public void cancel() {
        if (!busy) return;
        generation++;
        if (pending != null) pending.cancel();
        pending = null;
        busy = false;
        notifyChanged();
    }

    /** Starts a fresh conversation, cancelling any running request. */
    public void clear() {
        generation++;
        if (pending != null) pending.cancel();
        pending = null;
        busy = false;
        messages.clear();
        notifyChanged();
    }
}
