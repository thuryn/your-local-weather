package org.thosp.yourlocalweather;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.preference.PreferenceActivity;
import android.view.MenuItem;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import org.thosp.yourlocalweather.databinding.ActivitySettingsBinding;
import org.thosp.yourlocalweather.settings.fragments.MainSettingsFragment;
import org.thosp.yourlocalweather.utils.AppPreference;
import org.thosp.yourlocalweather.utils.LanguageUtil;

public class SettingsActivity extends AppCompatActivity implements
        PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    @SuppressWarnings("deprecation")
    public static final String EXTRA_SHOW_FRAGMENT = PreferenceActivity.EXTRA_SHOW_FRAGMENT;
    @SuppressWarnings("deprecation")
    public static final String EXTRA_SHOW_FRAGMENT_TITLE = PreferenceActivity.EXTRA_SHOW_FRAGMENT_TITLE;

    private ActivitySettingsBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        if (savedInstanceState == null) {
            String extraFragment = getIntent().getStringExtra(PreferenceActivity.EXTRA_SHOW_FRAGMENT);
            int extraTitleRes = getIntent().getIntExtra(PreferenceActivity.EXTRA_SHOW_FRAGMENT_TITLE, 0);
            Fragment initialFragment;
            if (extraFragment != null && !extraFragment.isEmpty()) {
                try {
                    initialFragment = getSupportFragmentManager().getFragmentFactory().instantiate(
                            getClassLoader(),
                            extraFragment);
                } catch (Exception e) {
                    initialFragment = new MainSettingsFragment();
                }
            } else {
                initialFragment = new MainSettingsFragment();
            }
            if (extraTitleRes != 0) {
                setTitle(extraTitleRes);
            }
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(binding.settingsContainer.getId(), initialFragment)
                    .commit();
        }

        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            if (getSupportFragmentManager().getBackStackEntryCount() == 0) {
                int extraTitleRes = getIntent().getIntExtra(PreferenceActivity.EXTRA_SHOW_FRAGMENT_TITLE, 0);
                if (extraTitleRes != 0) {
                    setTitle(extraTitleRes);
                } else {
                    setTitle(R.string.nav_menu_settings);
                }
            }
        });
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LanguageUtil.setLanguage(base, AppPreference.getInstance().getLanguage(base)));
    }

    @Override
    public boolean onPreferenceStartFragment(PreferenceFragmentCompat caller, Preference pref) {
        final Bundle args = pref.getExtras();

        final Fragment fragment = getSupportFragmentManager().getFragmentFactory().instantiate(
                getClassLoader(),
                pref.getFragment());

        fragment.setArguments(args);

        if (pref.getTitle() != null) {
            setTitle(pref.getTitle());
        }

        getSupportFragmentManager().beginTransaction()
                .replace(binding.settingsContainer.getId(), fragment)
                .addToBackStack(null)
                .commit();

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }

    public static class SettingsAlertDialog extends DialogFragment {

        private static final String ARG_MESSAGE_RES_ID = "org.thosp.yourlocalweather.message_res_id";

        public SettingsAlertDialog newInstance(int messageResId) {
            SettingsAlertDialog fragment = new SettingsAlertDialog();
            Bundle args = new Bundle();
            args.putInt(ARG_MESSAGE_RES_ID, messageResId);
            fragment.setArguments(args);
            return fragment;
        }

        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            int messageResId = getArguments().getInt(ARG_MESSAGE_RES_ID);
            AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
            builder.setMessage(messageResId);
            builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    Intent returnToMainActivity = new Intent(getActivity().getApplicationContext(), MainActivity.class);
                    startActivity(returnToMainActivity);
                }
            });
            return builder.create();
        }
    }
}
