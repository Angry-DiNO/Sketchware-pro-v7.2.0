package pro.sketchware.aistudio.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import java.util.ArrayList;
import java.util.List;

import pro.sketchware.R;
import pro.sketchware.aistudio.data.ProfileRepository;
import pro.sketchware.aistudio.provider.ProviderProfile;

/** Lists saved provider profiles: tap to activate, edit, delete, or add a new one. */
public class ProvidersFragment extends Fragment {
    private ProfileRepository repository;
    private final List<ProviderProfile> profiles = new ArrayList<>();
    private ProfileAdapter adapter;
    private View emptyState;
    private RecyclerView list;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_ai_providers, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repository = new ProfileRepository(requireContext());
        list = view.findViewById(R.id.ai_providers_list);
        emptyState = view.findViewById(R.id.ai_providers_empty);
        ExtendedFloatingActionButton add = view.findViewById(R.id.ai_providers_add);

        adapter = new ProfileAdapter();
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        add.setOnClickListener(v -> startActivity(new Intent(requireContext(), ProfileEditorActivity.class)));
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        profiles.clear();
        profiles.addAll(repository.list());
        adapter.notifyDataSetChanged();
        emptyState.setVisibility(profiles.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmDelete(ProviderProfile profile) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.ai_providers_delete_title)
                .setMessage(getString(R.string.ai_providers_delete_message, profile.name))
                .setPositiveButton(R.string.ai_providers_delete, (d, w) -> {
                    repository.delete(profile.id);
                    reload();
                    Toast.makeText(requireContext(), R.string.ai_providers_deleted, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ai_profile, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            ProviderProfile profile = profiles.get(position);
            boolean active = profile.id.equals(repository.getActiveId());
            boolean hasKey = repository.keys().has(profile.id);

            h.name.setText(profile.name);
            h.summary.setText(profile.summary());
            String keyText = getString(hasKey ? R.string.ai_providers_key_saved : R.string.ai_providers_key_missing);
            h.status.setText(active ? getString(R.string.ai_providers_active) + " · " + keyText : keyText);

            int container = MaterialColors.getColor(h.card, active
                    ? com.google.android.material.R.attr.colorPrimaryContainer
                    : com.google.android.material.R.attr.colorSurfaceContainerHigh);
            h.card.setCardBackgroundColor(container);

            h.card.setOnClickListener(v -> {
                repository.setActive(profile.id);
                notifyDataSetChanged();
                Toast.makeText(requireContext(),
                        getString(R.string.ai_providers_now_active, profile.name), Toast.LENGTH_SHORT).show();
            });
            h.edit.setOnClickListener(v -> startActivity(new Intent(requireContext(), ProfileEditorActivity.class)
                    .putExtra(ProfileEditorActivity.EXTRA_PROFILE_ID, profile.id)));
            h.delete.setOnClickListener(v -> confirmDelete(profile));
        }

        @Override
        public int getItemCount() {
            return profiles.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView name;
            final TextView summary;
            final TextView status;
            final ImageButton edit;
            final ImageButton delete;

            Holder(@NonNull View itemView) {
                super(itemView);
                card = itemView.findViewById(R.id.ai_profile_card);
                name = itemView.findViewById(R.id.ai_profile_name);
                summary = itemView.findViewById(R.id.ai_profile_summary);
                status = itemView.findViewById(R.id.ai_profile_status);
                edit = itemView.findViewById(R.id.ai_profile_edit);
                delete = itemView.findViewById(R.id.ai_profile_delete);
            }
        }
    }
}
