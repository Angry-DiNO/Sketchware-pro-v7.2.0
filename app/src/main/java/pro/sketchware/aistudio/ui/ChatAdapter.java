package pro.sketchware.aistudio.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.util.List;

import io.noties.markwon.Markwon;
import pro.sketchware.R;
import pro.sketchware.aistudio.data.ChatSession;

class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.Holder> {
    private final List<ChatSession.Message> items;
    private final Markwon markwon;

    ChatAdapter(Context context, List<ChatSession.Message> items) {
        this.items = items;
        this.markwon = Markwon.create(context);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ai_chat_message, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ChatSession.Message message = items.get(position);
        boolean user = "user".equals(message.role);

        int bg;
        int fg;
        if (message.error) {
            bg = MaterialColors.getColor(holder.bubble, com.google.android.material.R.attr.colorErrorContainer);
            fg = MaterialColors.getColor(holder.bubble, com.google.android.material.R.attr.colorOnErrorContainer);
        } else if (user) {
            bg = MaterialColors.getColor(holder.bubble, com.google.android.material.R.attr.colorPrimaryContainer);
            fg = MaterialColors.getColor(holder.bubble, com.google.android.material.R.attr.colorOnPrimaryContainer);
        } else {
            bg = MaterialColors.getColor(holder.bubble, com.google.android.material.R.attr.colorSurfaceContainerHigh);
            fg = MaterialColors.getColor(holder.bubble, com.google.android.material.R.attr.colorOnSurface);
        }
        holder.bubble.setCardBackgroundColor(bg);
        holder.text.setTextColor(fg);

        float density = holder.itemView.getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) holder.bubble.getLayoutParams();
        lp.gravity = user ? Gravity.END : Gravity.START;
        lp.setMarginStart(user ? (int) (48 * density) : 0);
        lp.setMarginEnd(user ? 0 : (int) (24 * density));
        holder.bubble.setLayoutParams(lp);

        if (user || message.error) {
            holder.text.setText(message.text);
        } else {
            markwon.setMarkdown(holder.text, message.text);
        }

        holder.bubble.setOnLongClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) v.getContext().getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("message", message.text));
                Toast.makeText(v.getContext(), R.string.ai_chat_copied, Toast.LENGTH_SHORT).show();
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView bubble;
        final TextView text;

        Holder(@NonNull View itemView) {
            super(itemView);
            bubble = itemView.findViewById(R.id.ai_msg_bubble);
            text = itemView.findViewById(R.id.ai_msg_text);
        }
    }
}
