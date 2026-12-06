/*
    This file is part of InviZible Pro.

    InviZible Pro is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    InviZible Pro is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with InviZible Pro.  If not, see <http://www.gnu.org/licenses/>.

    Copyright 2019-2026 by Garmatin Oleksandr invizible.soft@gmail.com
 */

package pan.alexander.tordnscrypt.wireguard;

import static pan.alexander.tordnscrypt.utils.logger.Logger.loge;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_APP_FILTER_MODE;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_EXCLUDED_APPS;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_INCLUDED_APPS;

import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.SparseBooleanArray;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.SimpleAdapter;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import pan.alexander.tordnscrypt.LangAppCompatActivity;
import pan.alexander.tordnscrypt.R;

public class WireguardAppsActivity extends LangAppCompatActivity {

    private static final String MODE_ALL = "all";
    private static final String MODE_INCLUDED = "included";
    private static final String MODE_EXCLUDED = "excluded";

    private RadioGroup rgWgMode;
    private ListView lvWgApps;
    private Button btnWgAppsSave;

    private final List<String> packages = new ArrayList<>();
    private boolean appsLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wireguard_apps);

        rgWgMode = findViewById(R.id.rgWgMode);
        lvWgApps = findViewById(R.id.lvWgApps);
        btnWgAppsSave = findViewById(R.id.btnWgAppsSave);

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        String mode = preferences.getString(WIREGUARD_APP_FILTER_MODE, MODE_ALL);
        if (MODE_INCLUDED.equals(mode)) {
            rgWgMode.check(R.id.rbModeIncluded);
        } else if (MODE_EXCLUDED.equals(mode)) {
            rgWgMode.check(R.id.rbModeExcluded);
        } else {
            rgWgMode.check(R.id.rbModeAll);
        }

        rgWgMode.setOnCheckedChangeListener((group, checkedId) -> applyChecksFromPrefs());

        btnWgAppsSave.setOnClickListener(view -> saveAndFinish());

        lvWgApps.setEnabled(!MODE_ALL.equals(mode));
        loadAppsInBackground();
    }

    private void loadAppsInBackground() {
        new Thread(() -> {
            List<Map<String, String>> items = new ArrayList<>();
            List<String> loadedPackages = new ArrayList<>();

            try {
                PackageManager packageManager = getPackageManager();
                List<ApplicationInfo> installed = packageManager.getInstalledApplications(0);
                String ownPackage = getPackageName();

                for (ApplicationInfo info : installed) {
                    if ((info.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                        continue;
                    }
                    if (info.packageName.equals(ownPackage)) {
                        continue;
                    }
                    String label = packageManager.getApplicationLabel(info).toString();
                    Map<String, String> item = new HashMap<>();
                    item.put("label", label);
                    item.put("package", info.packageName);
                    items.add(item);
                    loadedPackages.add(info.packageName);
                }

                Collections.sort(items, (a, b) -> {
                    String labelA = a.get("label") != null ? a.get("label") : "";
                    String labelB = b.get("label") != null ? b.get("label") : "";
                    return labelA.toLowerCase(Locale.getDefault())
                            .compareTo(labelB.toLowerCase(Locale.getDefault()));
                });
                // packages must follow the sorted order
                loadedPackages.clear();
                for (Map<String, String> item : items) {
                    loadedPackages.add(item.get("package"));
                }
            } catch (Exception e) {
                loge("WireguardAppsActivity loadApps", e);
            }

            runOnUiThread(() -> {
                packages.clear();
                packages.addAll(loadedPackages);
                appsLoaded = true;

                SimpleAdapter adapter = new SimpleAdapter(
                        WireguardAppsActivity.this,
                        items,
                        android.R.layout.simple_list_item_multiple_choice,
                        new String[]{"label", "package"},
                        new int[]{android.R.id.text1, android.R.id.text2}
                );
                lvWgApps.setAdapter(adapter);
                applyChecksFromPrefs();
            });
        }, "WireGuardAppsLoadThread").start();
    }

    private String currentMode() {
        int checkedId = rgWgMode.getCheckedRadioButtonId();
        if (checkedId == R.id.rbModeIncluded) {
            return MODE_INCLUDED;
        }
        if (checkedId == R.id.rbModeExcluded) {
            return MODE_EXCLUDED;
        }
        return MODE_ALL;
    }

    private void applyChecksFromPrefs() {
        if (!appsLoaded || lvWgApps == null) {
            return;
        }
        String mode = currentMode();
        lvWgApps.setEnabled(!MODE_ALL.equals(mode));

        lvWgApps.clearChoices();

        if (MODE_ALL.equals(mode)) {
            return;
        }

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        Set<String> saved = preferences.getStringSet(
                MODE_INCLUDED.equals(mode) ? WIREGUARD_INCLUDED_APPS : WIREGUARD_EXCLUDED_APPS,
                Collections.emptySet());
        if (saved == null) {
            return;
        }
        for (int i = 0; i < packages.size(); i++) {
            if (saved.contains(packages.get(i))) {
                lvWgApps.setItemChecked(i, true);
            }
        }
    }

    private void saveAndFinish() {
        String mode = currentMode();

        Set<String> checked = new HashSet<>();
        SparseBooleanArray positions = lvWgApps.getCheckedItemPositions();
        if (positions != null) {
            for (int i = 0; i < positions.size(); i++) {
                int position = positions.keyAt(i);
                if (positions.valueAt(i) && position >= 0 && position < packages.size()) {
                    checked.add(packages.get(position));
                }
            }
        }

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString(WIREGUARD_APP_FILTER_MODE, mode);
        editor.putStringSet(WIREGUARD_INCLUDED_APPS,
                MODE_INCLUDED.equals(mode) ? checked : Collections.emptySet());
        editor.putStringSet(WIREGUARD_EXCLUDED_APPS,
                MODE_EXCLUDED.equals(mode) ? checked : Collections.emptySet());
        editor.apply();

        Toast.makeText(this, R.string.wg_apps_saved, Toast.LENGTH_LONG).show();
        finish();
    }
}
