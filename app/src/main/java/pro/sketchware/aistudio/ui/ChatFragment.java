package pro.sketchware.aistudio.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import pro.sketchware.R;
import pro.sketchware.aistudio.data.ChatSession;
import pro.sketchware.aistudio.data.ProfileRepository;
import pro.sketchware.aistudio.provider.ProviderProfile;

public class ChatFragment extends Fragment implements ChatSession.Listener {
    private ChatSession session;
    private ChatAdapter adapter;
    private RecyclerView list;
    private View emptyState;
    private TextView emptyTitle;
    private TextView emptySubtitle;
    private MaterialButton emptyAction;
    private TextView banner;
    private LinearProgressIndicator progress;
    private EditText input;
    private ImageButton sendButton;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_ai_chat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = ChatSession.get();

        list = view.findViewById(R.id.ai_chat_list);
        emptyState = view.findViewById(R.id.ai_chat_empty);
        emptyTitle = view.findViewById(R.id.ai_chat_empty_title);
        emptySubtitle = view.findViewById(R.id.ai_chat_empty_subtitle);
        emptyAction = view.findViewById(R.id.ai_chat_empty_action);
        banner = view.findViewById(R.id.ai_chat_banner);
        progress = view.findViewById(R.id.ai_chat_progress);
        input = view.findViewById(R.id.ai_chat_input);
        sendButton = view.findViewById(R.id.ai_chat_send);

        adapter = new ChatAdapter(requireContext(), session.messages());
        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        layoutManager.setStackFromEnd(true);
        list.setLayoutManager(layoutManager);
        list.setAdapter(adapter);

        View.OnClickListener openProviders = v -> ((StudioActivity) requireActivity()).showProviders();
        banner.setOnClickListener(openProviders);
        emptyAction.setOnClickListener(openProviders);

        sendButton.setOnClickListener(v -> {
            if (session.isBusy()) {
                session.cancel();
                return;
            }
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            input.setText("");
            session.send(requireContext(), text);
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        session.setListener(this);
        refresh();
    }

    @Override
    public void onStop() {
        super.onStop();
        session.setListener(null);
    }

    @Override
    public void onSessionChanged() {
        refresh();
    }

    private void refresh() {
        if (getView() == null) return;
        ProviderProfile active = new ProfileRepository(requireContext()).getActive();
        banner.setText(active == null
                ? getString(R.string.ai_chat_banner_none)
                : active.name + " · " + active.summary());

        boolean hasMessages = !session.messages().isEmpty();
        adapter.notifyDataSetChanged();
        if (hasMessages) list.scrollToPosition(session.messages().size() - 1);

        emptyState.setVisibility(hasMessages ? View.GONE : View.VISIBLE);
        if (active == null) {
            emptyTitle.setText(R.string.ai_chat_no_profile_title);
            emptySubtitle.setText(R.string.ai_chat_no_profile_subtitle);
            emptyAction.setVisibility(View.VISIBLE);
        } else {
            emptyTitle.setText(R.string.ai_chat_empty_title);
            emptySubtitle.setText(R.string.ai_chat_empty_subtitle);
            emptyAction.setVisibility(View.GONE);
        }

        boolean busy = session.isBusy();
        progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        sendButton.setImageResource(busy ? R.drawable.ic_ai_stop : R.drawable.ic_ai_send);
        sendButton.setContentDescription(getString(busy ? R.string.ai_chat_stop : R.string.ai_chat_send));
    }
}
