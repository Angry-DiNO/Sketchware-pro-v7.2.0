package pro.sketchware.aistudio.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import pro.sketchware.aistudio.provider.ProviderProfile;
import pro.sketchware.aistudio.security.SecureKeyStore;

/** Persists provider profiles (without keys) and keeps the API keys in {@link SecureKeyStore}. */
public final class ProfileRepository {
    private static final String PREFS = "ai_studio_profiles";
    private static final String KEY_PROFILES = "profiles";
    private static final String KEY_ACTIVE = "active_id";

    private final SharedPreferences prefs;
    private final SecureKeyStore keyStore;
    private final Gson gson = new Gson();

    public ProfileRepository(Context context) {
        Context app = context.getApplicationContext();
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        keyStore = new SecureKeyStore(app);
    }

    public SecureKeyStore keys() {
        return keyStore;
    }

    public List<ProviderProfile> list() {
        String json = prefs.getString(KEY_PROFILES, null);
        if (json == null) return new ArrayList<>();
        try {
            List<ProviderProfile> result = gson.fromJson(json, new TypeToken<List<ProviderProfile>>() {
            }.getType());
            return result != null ? result : new ArrayList<>();
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    public ProviderProfile get(String id) {
        if (id == null) return null;
        for (ProviderProfile p : list()) {
            if (id.equals(p.id)) return p;
        }
        return null;
    }

    public ProviderProfile getActive() {
        ProviderProfile active = get(prefs.getString(KEY_ACTIVE, null));
        if (active != null) return active;
        List<ProviderProfile> all = list();
        return all.isEmpty() ? null : all.get(0);
    }

    public String getActiveId() {
        ProviderProfile active = getActive();
        return active == null ? null : active.id;
    }

    public void setActive(String id) {
        prefs.edit().putString(KEY_ACTIVE, id).apply();
    }

    /**
     * Inserts or updates a profile.
     *
     * @param apiKey new key to store; null or empty keeps the already stored key unchanged.
     * @return false if the key could not be encrypted/stored (the profile is then not saved).
     */
    public boolean save(ProviderProfile profile, String apiKey) {
        if (apiKey != null && !apiKey.isEmpty()) {
            if (profile.id == null) profile.id = UUID.randomUUID().toString();
            if (!keyStore.put(profile.id, apiKey)) return false;
        }
        if (profile.id == null) profile.id = UUID.randomUUID().toString();

        List<ProviderProfile> all = list();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (profile.id.equals(all.get(i).id)) {
                all.set(i, profile);
                replaced = true;
                break;
            }
        }
        if (!replaced) all.add(profile);
        prefs.edit().putString(KEY_PROFILES, gson.toJson(all)).apply();
        if (prefs.getString(KEY_ACTIVE, null) == null) setActive(profile.id);
        return true;
    }

    public void delete(String id) {
        List<ProviderProfile> all = list();
        all.removeIf(p -> id.equals(p.id));
        keyStore.remove(id);
        SharedPreferences.Editor editor = prefs.edit().putString(KEY_PROFILES, gson.toJson(all));
        if (id.equals(prefs.getString(KEY_ACTIVE, null))) {
            editor.putString(KEY_ACTIVE, all.isEmpty() ? null : all.get(0).id);
        }
        editor.apply();
    }
}
