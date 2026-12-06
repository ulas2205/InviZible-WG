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

package pan.alexander.tordnscrypt.wireguard_fragment;

import static pan.alexander.tordnscrypt.utils.enums.ModuleState.FAULT;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.RESTARTING;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.RUNNING;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.STARTING;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.STOPPING;
import static pan.alexander.tordnscrypt.modules.ModulesServiceActions.ACTION_START_DNSCRYPT;
import static pan.alexander.tordnscrypt.utils.logger.Logger.loge;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_DNS_VIA_DNSCRYPT;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;
import androidx.fragment.app.Fragment;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import pan.alexander.tordnscrypt.R;
import pan.alexander.tordnscrypt.modules.ModulesService;
import pan.alexander.tordnscrypt.modules.ModulesServiceActions;
import pan.alexander.tordnscrypt.modules.ModulesStatus;
import pan.alexander.tordnscrypt.utils.enums.ModuleState;
import pan.alexander.tordnscrypt.wireguard.WireguardAppsActivity;
import pan.alexander.tordnscrypt.wireguard.WireguardTunnelManager;

public class WireguardRunFragment extends Fragment implements View.OnClickListener,
        AdapterView.OnItemSelectedListener {

    private static final int REQUEST_VPN_PREPARE = 4101;
    private static final int REQUEST_IMPORT_CONF = 4102;
    private static final long POLL_INTERVAL_MS = 1000;
    private static final int MAX_IMPORT_SIZE_BYTES = 16 * 1024 * 1024;

    private Button btnWgStart;
    private Button btnWgImport;
    private Button btnWgDelete;
    private Button btnWgApps;
    private SwitchCompat swWgDnsCrypt;
    private Spinner spWgProfile;
    private TextView tvWgStatus;
    private TextView tvWgInfo;
    private ProgressBar pbWg;

    private boolean pendingStart = false;
    private boolean suppressSpinnerEvent = false;
    private List<String> profilesCache;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            updateUi();
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    public WireguardRunFragment() {
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view;
        try {
            view = inflater.inflate(R.layout.fragment_wireguard_run, container, false);
        } catch (Exception e) {
            loge("WireguardRunFragment onCreateView", e);
            throw e;
        }

        btnWgStart = view.findViewById(R.id.btnWgStart);
        btnWgImport = view.findViewById(R.id.btnWgImport);
        btnWgDelete = view.findViewById(R.id.btnWgDelete);
        spWgProfile = view.findViewById(R.id.spWgProfile);
        tvWgStatus = view.findViewById(R.id.tvWgStatus);
        tvWgInfo = view.findViewById(R.id.tvWgInfo);
        pbWg = view.findViewById(R.id.pbWg);
        btnWgApps = view.findViewById(R.id.btnWgApps);
        swWgDnsCrypt = view.findViewById(R.id.swWgDnsCrypt);

        if (btnWgStart == null || btnWgImport == null) {
            return view;
        }

        btnWgStart.setOnClickListener(this);
        btnWgImport.setOnClickListener(this);
        if (btnWgDelete != null) {
            btnWgDelete.setOnClickListener(this);
        }
        if (btnWgApps != null) {
            btnWgApps.setOnClickListener(this);
        }
        if (swWgDnsCrypt != null) {
            SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(requireContext());
            swWgDnsCrypt.setChecked(preferences.getBoolean(WIREGUARD_DNS_VIA_DNSCRYPT, false));
            swWgDnsCrypt.setOnCheckedChangeListener((buttonView, isChecked) -> {
                preferences.edit().putBoolean(WIREGUARD_DNS_VIA_DNSCRYPT, isChecked).apply();
                if (isChecked) {
                    sendModulesServiceAction(ACTION_START_DNSCRYPT);
                }
            });
        }
        if (spWgProfile != null) {
            spWgProfile.setOnItemSelectedListener(this);
        }

        updateUi();

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        handler.post(pollRunnable);
    }

    @Override
    public void onStop() {
        handler.removeCallbacks(pollRunnable);
        super.onStop();
    }

    @Override
    public void onClick(View view) {
        int viewId = view.getId();
        if (viewId == R.id.btnWgStart) {
            onStartButtonClick();
        } else if (viewId == R.id.btnWgImport) {
            onImportButtonClick();
        } else if (viewId == R.id.btnWgDelete) {
            onDeleteButtonClick();
        } else if (viewId == R.id.btnWgApps) {
            Context context = getContext();
            if (context != null) {
                startActivity(new Intent(context, WireguardAppsActivity.class));
            }
        }
    }

    @Override
    public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
        if (suppressSpinnerEvent || parent == null || parent.getAdapter() == null) {
            return;
        }
        Object item = parent.getAdapter().getItem(position);
        if (item == null) {
            return;
        }
        String profileName = item.toString();
        Context context = getContext();
        if (context == null) {
            return;
        }
        Context appContext = context.getApplicationContext();
        new Thread(() -> {
            WireguardTunnelManager.getInstance().selectProfile(appContext, profileName);
            handler.post(this::updateUi);
        }, "WireGuardSelectProfileThread").start();
    }

    @Override
    public void onNothingSelected(AdapterView<?> parent) {
    }

    private void onStartButtonClick() {
        ModuleState state = ModulesStatus.getInstance().getWireguardState();
        if (state == RUNNING || state == STARTING || state == RESTARTING || state == STOPPING) {
            sendModulesServiceAction(ModulesServiceActions.ACTION_STOP_WIREGUARD);
            return;
        }

        Activity activity = getActivity();
        if (activity == null) {
            return;
        }

        Intent prepareIntent = VpnService.prepare(activity);
        if (prepareIntent != null) {
            pendingStart = true;
            try {
                startActivityForResult(prepareIntent, REQUEST_VPN_PREPARE);
            } catch (Exception e) {
                pendingStart = false;
                loge("WireguardRunFragment prepare VPN", e);
                showToast(R.string.wg_permission_denied);
            }
            return;
        }

        sendModulesServiceAction(ModulesServiceActions.ACTION_START_WIREGUARD);
    }

    private void onImportButtonClick() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"text/plain", "application/octet-stream", "application/zip"});
        try {
            startActivityForResult(intent, REQUEST_IMPORT_CONF);
        } catch (ActivityNotFoundException e) {
            loge("WireguardRunFragment import picker", e);
            showToast(R.string.wg_import_error);
        }
    }

    private void onDeleteButtonClick() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        Context appContext = context.getApplicationContext();
        String profileName = WireguardTunnelManager.getInstance().getSelectedProfile(appContext);

        new Thread(() -> {
            try {
                WireguardTunnelManager.getInstance().deleteProfile(appContext, profileName);
                profilesCache = null;
                handler.post(() -> {
                    showToast(R.string.wg_profile_deleted);
                    updateUi();
                });
            } catch (Exception e) {
                loge("WireguardRunFragment delete profile", e);
                handler.post(() -> showToast(R.string.wg_profile_delete_error));
            }
        }, "WireGuardDeleteProfileThread").start();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VPN_PREPARE) {
            boolean shouldStart = pendingStart;
            pendingStart = false;
            if (shouldStart && resultCode == Activity.RESULT_OK) {
                sendModulesServiceAction(ModulesServiceActions.ACTION_START_WIREGUARD);
            } else if (shouldStart) {
                showToast(R.string.wg_permission_denied);
            }
        } else if (requestCode == REQUEST_IMPORT_CONF) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                importInBackground(data.getData());
            }
        }
    }

    private void importInBackground(Uri uri) {
        Context context = getContext();
        if (context == null) {
            return;
        }
        Context appContext = context.getApplicationContext();
        String displayName = queryDisplayName(appContext, uri);

        new Thread(() -> {
            try (InputStream inputStream = appContext.getContentResolver().openInputStream(uri)) {
                if (inputStream == null) {
                    throw new IllegalStateException("Cannot open selected file");
                }
                byte[] data = readAllLimited(inputStream, MAX_IMPORT_SIZE_BYTES);
                int imported = WireguardTunnelManager.getInstance()
                        .importProfileData(appContext, displayName, data);
                profilesCache = null;
                handler.post(() -> {
                    if (imported > 1) {
                        Context ctx = getContext();
                        if (ctx != null) {
                            Toast.makeText(ctx,
                                    getString(R.string.wg_import_zip_success, imported),
                                    Toast.LENGTH_LONG).show();
                        }
                    } else {
                        showToast(R.string.wg_import_success);
                    }
                    updateUi();
                });
            } catch (Exception e) {
                loge("WireguardRunFragment import profiles", e);
                handler.post(() -> showToast(R.string.wg_import_error));
            }
        }, "WireGuardImportThread").start();
    }

    private String queryDisplayName(Context context, Uri uri) {
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String name = cursor.getString(index);
                    if (name != null && !name.isEmpty()) {
                        return name;
                    }
                }
            }
        } catch (Exception e) {
            loge("WireguardRunFragment queryDisplayName", e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return "profile.conf";
    }

    private void sendModulesServiceAction(String action) {
        Activity activity = getActivity();
        if (activity == null) {
            return;
        }
        try {
            Intent intent = new Intent(activity, ModulesService.class);
            intent.setAction(action);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(activity, intent);
            } else {
                activity.startService(intent);
            }
        } catch (Exception e) {
            loge("WireguardRunFragment sendModulesServiceAction", e);
        }
        updateUi();
    }

    private void refreshProfiles(Context context) {
        if (spWgProfile == null) {
            return;
        }
        WireguardTunnelManager manager = WireguardTunnelManager.getInstance();
        List<String> profiles = manager.listProfiles(context.getApplicationContext());

        if (profilesCache == null || !profilesCache.equals(profiles)) {
            profilesCache = new ArrayList<>(profiles);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    context,
                    android.R.layout.simple_spinner_item,
                    profiles
            );
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spWgProfile.setAdapter(adapter);

            int selectedIndex = profiles.indexOf(
                    manager.getSelectedProfile(context.getApplicationContext()));
            if (selectedIndex >= 0 && selectedIndex != spWgProfile.getSelectedItemPosition()) {
                suppressSpinnerEvent = true;
                spWgProfile.setSelection(selectedIndex);
                suppressSpinnerEvent = false;
            }
        }
        spWgProfile.setEnabled(!profiles.isEmpty());
    }

    private void updateUi() {
        if (tvWgStatus == null || btnWgStart == null || btnWgImport == null) {
            return;
        }
        Context context = getContext();
        if (context == null) {
            return;
        }

        WireguardTunnelManager manager = WireguardTunnelManager.getInstance();

        if (!WireguardTunnelManager.isSupported()) {
            tvWgStatus.setText(R.string.wg_unsupported_sdk);
            if (tvWgInfo != null) {
                tvWgInfo.setText("");
            }
            btnWgStart.setEnabled(false);
            btnWgImport.setEnabled(false);
            if (btnWgDelete != null) {
                btnWgDelete.setEnabled(false);
            }
            if (btnWgApps != null) {
                btnWgApps.setEnabled(false);
            }
            if (swWgDnsCrypt != null) {
                swWgDnsCrypt.setEnabled(false);
            }
            if (spWgProfile != null) {
                spWgProfile.setEnabled(false);
            }
            if (pbWg != null) {
                pbWg.setVisibility(View.GONE);
            }
            return;
        }

        refreshProfiles(context);

        boolean hasConfig = manager.hasConfig(context.getApplicationContext());
        ModuleState state = ModulesStatus.getInstance().getWireguardState();

        int statusTextId;
        boolean transitional = false;
        boolean runningLike = false;
        switch (state) {
            case RUNNING:
                statusTextId = R.string.wg_state_running;
                runningLike = true;
                break;
            case STARTING:
            case RESTARTING:
                statusTextId = R.string.wg_state_starting;
                transitional = true;
                runningLike = true;
                break;
            case STOPPING:
                statusTextId = R.string.wg_state_stopping;
                transitional = true;
                runningLike = true;
                break;
            case FAULT:
                statusTextId = R.string.wg_state_fault;
                break;
            case STOPPED:
            case UNDEFINED:
            default:
                statusTextId = R.string.wg_state_stopped;
                break;
        }
        tvWgStatus.setText(statusTextId);

        if (tvWgInfo != null) {
            if (hasConfig) {
                String info = manager.getInfo(context.getApplicationContext());
                tvWgInfo.setText(info.isEmpty() ? getString(R.string.wg_config_imported) : info);
            } else {
                tvWgInfo.setText(R.string.wg_no_config);
            }
        }

        btnWgImport.setEnabled(true);
        if (btnWgDelete != null) {
            btnWgDelete.setEnabled(hasConfig);
        }
        btnWgStart.setEnabled(runningLike || hasConfig);
        btnWgStart.setText(runningLike ? R.string.wg_btn_stop : R.string.wg_btn_start);

        if (pbWg != null) {
            pbWg.setVisibility(transitional ? View.VISIBLE : View.GONE);
        }
    }

    private void showToast(int textResId) {
        Context context = getContext();
        if (context != null) {
            Toast.makeText(context, textResId, Toast.LENGTH_LONG).show();
        }
    }

    private byte[] readAllLimited(InputStream inputStream, int maxBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        int total = 0;
        while ((read = inputStream.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IllegalArgumentException("Selected file is too large");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
