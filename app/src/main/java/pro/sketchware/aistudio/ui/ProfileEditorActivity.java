package pro.sketchware.aistudio.ui;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Collections;
import java.util.Locale;

import okhttp3.Call;
import pro.sketchware.R;
import pro.sketchware.aistudio.data.ProfileRepository;
import pro.sketchware.aistudio.provider.ChatTurn;
import pro.sketchware.aistudio.provider.ProviderClient;
import pro.sketchware.aistudio.provider.ProviderProfile;
import pro.sketchware.aistudio.provider.ProviderType;

/** Create or edit a provider profile, test it against the real endpoint, and save it. */
public class ProfileEditorActivity extends AppCompatActivity {
    public static final String EXTRA_PROFILE_ID = "profile_id";

    private final ProviderType[] types = ProviderType.values();

    private ProfileRepository repository;
    private ProviderProfile editing;
    private Call testCall;

    private Spinner providerSpinner;
    private TextInputLayout nameLayout, urlLayout, keyLayout, modelLayout, tempLayout, tokensLayout, timeoutLayout;
    private TextInputEditText nameInput, urlInput, keyInput, modelInput, tempInput, tokensInput, timeoutInput;
    private MaterialButton testButton;
    private LinearProgressIndicator progress;
    private TextView testResult;

    private String lastDefaultUrl = "";
    private String lastDefaultModel = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_profile_editor);
        repository = new ProfileRepository(this);
        editing = repository.get(getIntent().getStringExtra(EXTRA_PROFILE_ID));

        MaterialToolbar toolbar = findViewById(R.id.ai_editor_toolbar);
        toolbar.setTitle(editing == null ? R.string.ai_editor_title_new : R.string.ai_editor_title_edit);
        toolbar.setNavigationOnClickListener(v -> finish());

        providerSpinner = findViewById(R.id.ai_editor_provider);
        nameLayout = findViewById(R.id.ai_editor_name_layout);
        urlLayout = findViewById(R.id.ai_editor_url_layout);
        keyLayout = findViewById(R.id.ai_editor_key_layout);
        modelLayout = findViewById(R.id.ai_editor_model_layout);
        tempLayout = findViewById(R.id.ai_editor_temp_layout);
        tokensLayout = findViewById(R.id.ai_editor_tokens_layout);
        timeoutLayout = findViewById(R.id.ai_editor_timeout_layout);
        nameInput = findViewById(R.id.ai_editor_name);
        urlInput = findViewById(R.id.ai_editor_url);
        keyInput = findViewById(R.id.ai_editor_key);
        modelInput = findViewById(R.id.ai_editor_model);
        tempInput = findViewById(R.id.ai_editor_temp);
        tokensInput = findViewById(R.id.ai_editor_tokens);
        timeoutInput = findViewById(R.id.ai_editor_timeout);
        testButton = findViewById(R.id.ai_editor_test);
        progress = findViewById(R.id.ai_editor_progress);
        testResult = findViewById(R.id.ai_editor_test_result);

        String[] labels = new String[types.length];
        for (int i = 0; i < types.length; i++) labels[i] = types[i].displayName;
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
        providerSpinner.setAdapter(adapter);

        int selected = ProviderType.OPENAI.ordinal();
        if (editing != null) {
            ProviderType type = editing.providerType();
            selected = type.ordinal();
            nameInput.setText(editing.name);
            urlInput.setText(editing.baseUrl);
            modelInput.setText(editing.model);
            tempInput.setText(formatTemperature(editing.temperature));
            tokensInput.setText(String.valueOf(editing.maxTokens));
            timeoutInput.setText(String.valueOf(editing.timeoutSec));
            lastDefaultUrl = type.defaultBaseUrl;
            lastDefaultModel = type.defaultModel;
            keyLayout.setHint(getString(repository.keys().has(editing.id)
                    ? R.string.ai_editor_api_key_keep : R.string.ai_editor_api_key));
        } else {
            ProviderProfile defaults = new ProviderProfile();
            tempInput.setText(formatTemperature(defaults.temperature));
            tokensInput.setText(String.valueOf(defaults.maxTokens));
            timeoutInput.setText(String.valueOf(defaults.timeoutSec));
        }

        providerSpinner.setSelection(selected, false);
        providerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applyProviderDefaults(types[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        if (editing == null) applyProviderDefaults(types[selected]);

        testButton.setOnClickListener(v -> runTest());
        findViewById(R.id.ai_editor_save).setOnClickListener(v -> save());
    }

    private void applyProviderDefaults(ProviderType type) {
        String url = textOf(urlInput);
        if (url.isEmpty() || url.equals(lastDefaultUrl)) urlInput.setText(type.defaultBaseUrl);
        String model = textOf(modelInput);
        if (model.isEmpty() || model.equals(lastDefaultModel)) modelInput.setText(type.defaultModel);
        lastDefaultUrl = type.defaultBaseUrl;
        lastDefaultModel = type.defaultModel;
    }

    private static String formatTemperature(float value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private static String textOf(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private ProviderType selectedType() {
        return types[providerSpinner.getSelectedItemPosition()];
    }

    private void clearErrors() {
        for (TextInputLayout l : new TextInputLayout[]{nameLayout, urlLayout, keyLayout, modelLayout, tempLayout, tokensLayout, timeoutLayout}) {
            l.setError(null);
        }
    }

    /**
     * Validates the form and returns a profile (id preserved when editing), or null after showing
     * field errors. The name is only required when saving, not when testing.
     */
    private ProviderProfile readForm(boolean forSave) {
        clearErrors();
        boolean ok = true;
        ProviderType type = selectedType();

        String name = textOf(nameInput);
        if (forSave && name.isEmpty()) {
            nameLayout.setError(getString(R.string.ai_editor_err_name));
            ok = false;
        }

        String url = textOf(urlInput);
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme();
        boolean schemeOk = "https".equalsIgnoreCase(scheme)
                || ("http".equalsIgnoreCase(scheme) && type == ProviderType.CUSTOM);
        if (uri.getHost() == null || scheme == null) {
            urlLayout.setError(getString(R.string.ai_editor_err_url));
            ok = false;
        } else if (!schemeOk) {
            urlLayout.setError(getString(R.string.ai_editor_err_https));
            ok = false;
        }

        String model = textOf(modelInput);
        if (model.isEmpty()) {
            modelLayout.setError(getString(R.string.ai_editor_err_model));
            ok = false;
        }

        float maxTemp = type == ProviderType.CLAUDE ? 1f : 2f;
        float temperature = 0.7f;
        try {
            temperature = Float.parseFloat(textOf(tempInput).replace(',', '.'));
            if (temperature < 0f || temperature > maxTemp) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            tempLayout.setError(getString(R.string.ai_editor_err_temperature, formatTemperature(maxTemp)));
            ok = false;
        }

        int maxTokens = 0;
        try {
            maxTokens = Integer.parseInt(textOf(tokensInput));
            if (maxTokens < 1 || maxTokens > 200000) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            tokensLayout.setError(getString(R.string.ai_editor_err_tokens));
            ok = false;
        }

        int timeout = 0;
        try {
            timeout = Integer.parseInt(textOf(timeoutInput));
            if (timeout < 5 || timeout > 600) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            timeoutLayout.setError(getString(R.string.ai_editor_err_timeout));
            ok = false;
        }

        String typedKey = textOf(keyInput);
        boolean hasStoredKey = editing != null && repository.keys().has(editing.id);
        if (type.keyRequired && typedKey.isEmpty() && !hasStoredKey) {
            keyLayout.setError(getString(R.string.ai_editor_err_key));
            ok = false;
        }

        if (!ok) return null;

        ProviderProfile profile = new ProviderProfile();
        profile.id = editing == null ? null : editing.id;
        profile.name = name;
        profile.type = type.name();
        profile.baseUrl = url;
        profile.model = model;
        profile.temperature = temperature;
        profile.maxTokens = maxTokens;
        profile.timeoutSec = timeout;
        return profile;
    }

    private void runTest() {
        ProviderProfile profile = readForm(false);
        if (profile == null) return;

        String key = textOf(keyInput);
        if (key.isEmpty() && editing != null) {
            String stored = repository.keys().get(editing.id);
            if (stored != null) key = stored;
        }

        if (testCall != null) testCall.cancel();
        testButton.setEnabled(false);
        testButton.setText(R.string.ai_editor_testing);
        progress.setVisibility(View.VISIBLE);
        testResult.setText("");

        testCall = ProviderClient.send(profile, key,
                Collections.singletonList(new ChatTurn("user", "Reply with the single word: pong")),
                32, new ProviderClient.Result() {
                    @Override
                    public void onSuccess(String text, long elapsedMs) {
                        if (isFinishing() || isDestroyed()) return;
                        String reply = text.trim().isEmpty() ? "(no text)" : text.trim();
                        if (reply.length() > 80) reply = reply.substring(0, 80) + "...";
                        showTestResult(getString(R.string.ai_editor_test_ok, elapsedMs, reply), false);
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing() || isDestroyed()) return;
                        showTestResult(getString(R.string.ai_editor_test_failed, message), true);
                    }
                });
    }

    private void showTestResult(String message, boolean error) {
        testButton.setEnabled(true);
        testButton.setText(R.string.ai_editor_test);
        progress.setVisibility(View.INVISIBLE);
        testResult.setText(message);
        testResult.setTextColor(MaterialColors.getColor(testResult, error
                ? com.google.android.material.R.attr.colorError
                : com.google.android.material.R.attr.colorPrimary));
    }

    private void save() {
        ProviderProfile profile = readForm(true);
        if (profile == null) return;
        if (!repository.save(profile, textOf(keyInput))) {
            Toast.makeText(this, R.string.ai_editor_save_failed, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, R.string.ai_editor_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        if (testCall != null) testCall.cancel();
        super.onDestroy();
    }
}
