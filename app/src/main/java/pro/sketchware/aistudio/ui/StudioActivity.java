package pro.sketchware.aistudio.ui;

import android.os.Bundle;
import android.view.MenuItem;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationView;

import pro.sketchware.R;
import pro.sketchware.aistudio.data.ChatSession;

/** Host of the AI Studio inside Sketchware Pro: drawer navigation plus the Chat and Providers screens. */
public class StudioActivity extends AppCompatActivity {
    private static final String TAG_CHAT = "ai_chat";
    private static final String TAG_PROVIDERS = "ai_providers";

    private DrawerLayout drawer;
    private NavigationView navigation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_studio);

        drawer = findViewById(R.id.ai_drawer_layout);
        navigation = findViewById(R.id.ai_nav_view);
        MaterialToolbar toolbar = findViewById(R.id.ai_toolbar);
        setSupportActionBar(toolbar);

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(this, drawer, toolbar,
                R.string.ai_studio_open_drawer, R.string.ai_studio_close_drawer);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        navigation.setNavigationItemSelectedListener(this::onNavigationItem);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(navigation)) {
                    drawer.closeDrawer(navigation);
                } else if (getSupportFragmentManager().findFragmentByTag(TAG_PROVIDERS) != null
                        && getSupportFragmentManager().findFragmentByTag(TAG_PROVIDERS).isVisible()) {
                    showChat();
                } else {
                    finish();
                }
            }
        });

        if (savedInstanceState == null) {
            showChat();
        } else {
            updateTitleForCurrentFragment();
        }
    }

    private boolean onNavigationItem(@NonNull MenuItem item) {
        int id = item.getItemId();
        boolean selectDestination = false;
        if (id == R.id.ai_nav_chat) {
            showChat();
            selectDestination = true;
        } else if (id == R.id.ai_nav_providers) {
            showProviders();
            selectDestination = true;
        } else if (id == R.id.ai_nav_new_chat) {
            ChatSession.get().clear();
            showChat();
        } else if (id == R.id.ai_nav_close) {
            finish();
        }
        drawer.closeDrawer(navigation);
        return selectDestination;
    }

    public void showChat() {
        show(new ChatFragment(), TAG_CHAT, R.string.ai_studio_title, R.id.ai_nav_chat);
    }

    public void showProviders() {
        show(new ProvidersFragment(), TAG_PROVIDERS, R.string.ai_providers_title, R.id.ai_nav_providers);
    }

    private void show(Fragment fragment, String tag, int titleRes, int navId) {
        Fragment existing = getSupportFragmentManager().findFragmentByTag(tag);
        if (existing != null && existing.isVisible()) {
            navigation.setCheckedItem(navId);
            return;
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.ai_content, fragment, tag)
                .commit();
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(titleRes);
        navigation.setCheckedItem(navId);
    }

    private void updateTitleForCurrentFragment() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.ai_content);
        boolean providers = current instanceof ProvidersFragment;
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(providers ? R.string.ai_providers_title : R.string.ai_studio_title);
        }
        navigation.setCheckedItem(providers ? R.id.ai_nav_providers : R.id.ai_nav_chat);
    }
}
