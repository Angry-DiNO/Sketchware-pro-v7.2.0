package pro.sketchware.aistudio.provider;

/** One message of a conversation as sent to a provider. Role is "user" or "assistant". */
public class ChatTurn {
    public final String role;
    public final String content;

    public ChatTurn(String role, String content) {
        this.role = role;
        this.content = content;
    }
}
