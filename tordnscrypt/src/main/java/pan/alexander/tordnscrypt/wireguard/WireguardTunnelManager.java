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

import android.content.Context;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Build;
import android.os.Process;

import androidx.preference.PreferenceManager;

import com.wireguard.android.backend.Backend;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.BadConfigException;
import com.wireguard.config.Config;
import com.wireguard.config.Interface;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import eu.chainfire.libsuperuser.Shell;
import pan.alexander.tordnscrypt.App;
import pan.alexander.tordnscrypt.modules.ModulesStatus;
import pan.alexander.tordnscrypt.settings.PathVars;
import pan.alexander.tordnscrypt.utils.enums.ModuleState;
import pan.alexander.tordnscrypt.utils.enums.VPNReason;
import pan.alexander.tordnscrypt.vpn.service.ServiceVPNHelper;

import static pan.alexander.tordnscrypt.utils.enums.ModuleState.FAULT;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.RUNNING;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.STARTING;
import static pan.alexander.tordnscrypt.utils.enums.ModuleState.STOPPED;
import static pan.alexander.tordnscrypt.utils.logger.Logger.loge;
import static pan.alexander.tordnscrypt.utils.logger.Logger.logi;
import static pan.alexander.tordnscrypt.utils.logger.Logger.logw;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_APP_FILTER_MODE;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_DNS_VIA_DNSCRYPT;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_ENABLED;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_EXCLUDED_APPS;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_INCLUDED_APPS;
import static pan.alexander.tordnscrypt.utils.preferences.PreferenceKeys.WIREGUARD_SELECTED_PROFILE;

/**
 * Single WireGuard tunnel ("wg0") backed by the official tunnel library
 * (com.wireguard.android:tunnel, Go userspace backend). Keeps its state in
 * ModulesStatus like the other modules so the existing UI/state loop patterns
 * can be reused without changes. Callers must invoke start/stop/import
 * methods from a background thread: GoBackend.setState blocks.
 *
 * Profiles are stored as .conf files under app_data/wireguard/profiles.
 * The legacy single file app_data/wireguard/wg0.conf is still honoured as
 * the "wg0" profile for backward compatibility.
 */
public class WireguardTunnelManager implements Tunnel {

    public static final String TUNNEL_NAME = "wg0";

    private static final int MAX_CONFIG_SIZE_BYTES = 1024 * 1024;
    private static final int MAX_ZIP_SIZE_BYTES = 16 * 1024 * 1024;
    private static final int MAX_ZIP_ENTRIES = 64;
    private static final int START_ATTEMPTS = 3;
    private static final long START_RETRY_DELAY_MS = 600;
    private static final int MAX_PROFILE_NAME_LENGTH = 48;

    private static volatile WireguardTunnelManager instance;

    private final Object lock = new Object();
    private volatile Backend backend;
    private volatile boolean dnsRedirectApplied = false;
    private volatile String infoCache = "";
    private volatile String infoProfile = "";

    private WireguardTunnelManager() {
    }

    public static WireguardTunnelManager getInstance() {
        WireguardTunnelManager local = instance;
        if (local == null) {
            synchronized (WireguardTunnelManager.class) {
                local = instance;
                if (local == null) {
                    local = new WireguardTunnelManager();
                    instance = local;
                }
            }
        }
        return local;
    }

    /** The tunnel library sets minSdk 24; the app itself supports API 23. */
    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N;
    }

    @Override
    public String getName() {
        return TUNNEL_NAME;
    }

    @Override
    public void onStateChange(Tunnel.State state) {
        ModulesStatus.getInstance().setWireguardState(
                state == Tunnel.State.UP ? RUNNING : STOPPED
        );
        logi("WireGuard tunnel state change: " + state);
    }

    public boolean hasConfig(Context context) {
        File configFile = getActiveConfigFile(context);
        return configFile.isFile() && configFile.length() > 0;
    }

    public String getSelectedProfile(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        String selected = preferences.getString(WIREGUARD_SELECTED_PROFILE, null);
        List<String> profiles = listProfiles(context);
        if (selected != null && profiles.contains(selected)) {
            return selected;
        }
        if (profiles.contains(TUNNEL_NAME)) {
            return TUNNEL_NAME;
        }
        if (!profiles.isEmpty()) {
            return profiles.get(0);
        }
        return selected != null ? selected : TUNNEL_NAME;
    }

    public void setSelectedProfile(Context context, String profileName) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        preferences.edit().putString(WIREGUARD_SELECTED_PROFILE, profileName).apply();
        infoCache = "";
        infoProfile = "";
    }

    public void selectProfile(Context context, String profileName) {
        synchronized (lock) {
            setSelectedProfile(context, profileName);
            if (hasConfig(context)) {
                try {
                    updateInfoCache(profileName, loadConfig(context));
                } catch (Exception e) {
                    logw("WireGuard selectProfile parse failed", e);
                }
            }
        }
    }

    public List<String> listProfiles(Context context) {
        LinkedHashSet<String> names = new LinkedHashSet<>();

        File dir = getProfilesDir(context);
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase(Locale.US).endsWith(".conf")) {
                    names.add(profileNameOfFile(file));
                }
            }
        }

        if (getLegacyConfigFile(context).isFile()) {
            names.add(TUNNEL_NAME);
        }

        List<String> result = new ArrayList<>(names);
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    public int importProfileData(Context context, String displayName, byte[] data) throws Exception {
        if (isZip(data)) {
            return importZipData(context, data);
        }
        return importSingleData(context, displayName, data);
    }

    public void deleteProfile(Context context, String profileName) {
        synchronized (lock) {
            if (ModulesStatus.getInstance().getWireguardState() == RUNNING
                    || ModulesStatus.getInstance().getWireguardState() == ModuleState.STARTING) {
                stop(context);
            }

            boolean deleted = false;
            File profileFile = getProfileFile(context, profileName);
            if (profileFile.isFile()) {
                deleted = profileFile.delete();
            }
            if (!deleted && TUNNEL_NAME.equals(profileName)) {
                File legacy = getLegacyConfigFile(context);
                deleted = legacy.isFile() && legacy.delete();
            }

            if (profileName.equals(getSelectedProfile(context))) {
                List<String> remaining = listProfiles(context);
                SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
                if (remaining.isEmpty()) {
                    preferences.edit().remove(WIREGUARD_SELECTED_PROFILE).apply();
                } else {
                    preferences.edit().putString(WIREGUARD_SELECTED_PROFILE, remaining.get(0)).apply();
                }
            }
            infoCache = "";
            infoProfile = "";
            logi("WireGuard profile deleted: " + profileName + " deleted=" + deleted);
        }
    }

    public String getInfo(Context context) {
        String selected = getSelectedProfile(context);
        if (selected.equals(infoProfile) && !infoCache.isEmpty()) {
            return infoCache;
        }
        if (hasConfig(context)) {
            try {
                Config config = loadConfig(context);
                updateInfoCache(selected, config);
                return infoCache;
            } catch (Exception e) {
                logw("WireGuard getInfo parse failed", e);
            }
        }
        return infoCache;
    }

    public void start(Context context) throws Exception {
        synchronized (lock) {
            if (!isSupported()) {
                throw new IllegalStateException("WireGuard requires Android 7.0 (API 24) or newer");
            }
            if (!hasConfig(context)) {
                throw new IllegalStateException("WireGuard configuration is not imported");
            }
            if (VpnService.prepare(context.getApplicationContext()) != null) {
                throw new IllegalStateException("VPN permission is required");
            }

            String profile = getSelectedProfile(context);
            Config baseConfig = loadConfig(context);
            Config config = buildEffectiveConfig(context, baseConfig);

            if (isDnsViaDnscrypt(context)) {
                startLocalDnsInterception(context);
            }

            // Android allows a single active VPN. Stop the InviZible
            // ServiceVPN tunnel before establishing the WireGuard tunnel.
            ServiceVPNHelper.stop(VPNReason.WIREGUARD_TUNNEL_START, context);

            ModulesStatus.getInstance().setWireguardState(STARTING);
            Backend wgBackend = getOrCreateBackend(context);

            Exception lastError = null;
            for (int attempt = 0; attempt < START_ATTEMPTS; attempt++) {
                try {
                    wgBackend.setState(this, Tunnel.State.UP, config);
                    ModulesStatus.getInstance().setWireguardState(RUNNING);
                    saveEnabledPref(context, true);
                    updateInfoCache(profile, config);
                    logi("WireGuard tunnel started, profile: " + profile);
                    return;
                } catch (Exception e) {
                    lastError = e;
                    logw("WireGuard tunnel start attempt failed", e);
                    try {
                        Thread.sleep(START_RETRY_DELAY_MS);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

            stopLocalDnsInterception();
            ModulesStatus.getInstance().setWireguardState(FAULT);
            if (lastError != null) {
                throw lastError;
            }
            throw new IllegalStateException("WireGuard failed to start");
        }
    }

    public void stop(Context context) {
        synchronized (lock) {
            stopLocalDnsInterception();
            saveEnabledPref(context, false);
            Backend wgBackend = backend;
            if (wgBackend != null) {
                try {
                    wgBackend.setState(this, Tunnel.State.DOWN, null);
                } catch (Exception e) {
                    loge("WireGuard tunnel stop failed", e);
                }
            }
            ModulesStatus.getInstance().setWireguardState(STOPPED);
        }
    }

    public void stopQuietly(Context context) {
        try {
            stop(context);
        } catch (Exception e) {
            logw("WireGuard tunnel stopQuietly failed", e);
            ModulesStatus.getInstance().setWireguardState(STOPPED);
        }
    }

    private int importSingleData(Context context, String displayName, byte[] data) throws Exception {
        Config config = Config.parse(new ByteArrayInputStream(data));

        String baseName = sanitizeProfileName(displayName);
        File configFile = writeUniqueProfile(context, baseName, data);
        String profileName = profileNameOfFile(configFile);
        setSelectedProfile(context, profileName);
        updateInfoCache(profileName, config);
        logi("WireGuard profile imported: " + profileName);
        return 1;
    }

    private int importZipData(Context context, byte[] data) throws Exception {
        if (data.length > MAX_ZIP_SIZE_BYTES) {
            throw new IllegalArgumentException("WireGuard zip archive is too large");
        }

        int imported = 0;
        String firstImported = null;

        try (ZipInputStream zipInput = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            int entriesSeen = 0;
            while ((entry = zipInput.getNextEntry()) != null) {
                entriesSeen++;
                if (entriesSeen > MAX_ZIP_ENTRIES) {
                    break;
                }
                if (entry.isDirectory()) {
                    continue;
                }
                String entryName = entry.getName();
                if (!entryName.toLowerCase(Locale.US).endsWith(".conf")) {
                    continue;
                }

                byte[] entryBytes;
                try {
                    entryBytes = readAllLimited(zipInput, MAX_CONFIG_SIZE_BYTES);
                } catch (IllegalArgumentException tooLarge) {
                    logw("WireGuard zip entry skipped (too large): " + entryName, tooLarge);
                    continue;
                }

                Config config;
                try {
                    config = Config.parse(new ByteArrayInputStream(entryBytes));
                } catch (Exception invalid) {
                    logw("WireGuard zip entry skipped (invalid config): " + entryName, invalid);
                    continue;
                }

                String baseName = sanitizeProfileName(entryName);
                File configFile = writeUniqueProfile(context, baseName, entryBytes);
                String profileName = profileNameOfFile(configFile);
                if (firstImported == null) {
                    firstImported = profileName;
                }
                updateInfoCache(profileName, config);
                imported++;
            }
        }

        if (imported == 0) {
            throw new IllegalArgumentException("No valid WireGuard profiles found in zip");
        }

        if (firstImported != null) {
            setSelectedProfile(context, firstImported);
        }
        logi("WireGuard zip import finished: " + imported + " profile(s)");
        return imported;
    }

    private File writeUniqueProfile(Context context, String baseName, byte[] data) throws IOException {
        File dir = getProfilesDir(context);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File configFile = new File(dir, baseName + ".conf");
        int suffix = 2;
        while (configFile.exists()) {
            configFile = new File(dir, baseName + "-" + suffix + ".conf");
            suffix++;
        }
        try (FileOutputStream out = new FileOutputStream(configFile)) {
            out.write(data);
        }
        return configFile;
    }

    public boolean isDnsViaDnscrypt(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getBoolean(WIREGUARD_DNS_VIA_DNSCRYPT, false);
    }

    private int getDnscryptPort(Context context) {
        try {
            PathVars pathVars = App.getInstance().getDaggerComponent().getPathVars().get();
            String raw = pathVars.getDNSCryptPort();
            if (raw != null) {
                int colon = raw.lastIndexOf(':');
                String portPart = colon >= 0 ? raw.substring(colon + 1) : raw;
                portPart = portPart.replaceAll("\\D+", "");
                if (!portPart.isEmpty()) {
                    int port = Integer.parseInt(portPart);
                    if (port > 0 && port <= 65535) {
                        return port;
                    }
                }
            }
        } catch (Exception e) {
            logw("WireGuard getDnscryptPort failed, using 5354", e);
        }
        return 5354;
    }

    private Config buildEffectiveConfig(Context context, Config baseConfig) throws BadConfigException {
        Interface source = baseConfig.getInterface();

        Interface.Builder interfaceBuilder = new Interface.Builder();
        interfaceBuilder.setKeyPair(source.getKeyPair());
        interfaceBuilder.addAddresses(source.getAddresses());
        interfaceBuilder.addDnsSearchDomains(source.getDnsSearchDomains());
        if (source.getListenPort().isPresent()) {
            interfaceBuilder.setListenPort(source.getListenPort().get());
        }
        if (source.getMtu().isPresent()) {
            interfaceBuilder.setMtu(source.getMtu().get());
        }

        // Keep the profile DNS as-is (see startLocalDnsInterception):
        // loopback DNS servers are rejected by VpnService.Builder.
        interfaceBuilder.addDnsServers(source.getDnsServers());

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        String filterMode = preferences.getString(WIREGUARD_APP_FILTER_MODE, "all");
        java.util.Set<String> includedApps = preferences.getStringSet(
                WIREGUARD_INCLUDED_APPS, java.util.Collections.emptySet());
        java.util.Set<String> excludedApps = preferences.getStringSet(
                WIREGUARD_EXCLUDED_APPS, java.util.Collections.emptySet());

        if ("included".equals(filterMode) && includedApps != null && !includedApps.isEmpty()) {
            interfaceBuilder.includeApplications(includedApps);
        } else if ("excluded".equals(filterMode) && excludedApps != null && !excludedApps.isEmpty()) {
            interfaceBuilder.excludeApplications(excludedApps);
        } else {
            interfaceBuilder.includeApplications(source.getIncludedApplications());
            interfaceBuilder.excludeApplications(source.getExcludedApplications());
        }

        Config.Builder configBuilder = new Config.Builder();
        configBuilder.setInterface(interfaceBuilder.build());
        configBuilder.addPeers(baseConfig.getPeers());
        return configBuilder.build();
    }

    private void startLocalDnsInterception(Context context) throws Exception {
        if (!ModulesStatus.getInstance().isRootAvailable()) {
            throw new IllegalStateException(
                    "DNS via DNSCrypt in WireGuard mode requires root");
        }
        // The profile DNS stays untouched: Android's VpnService.Builder
        // rejects loopback DNS servers ("Bad address"). Instead, port 53
        // traffic is redirected to the local DNSCrypt proxy with iptables,
        // so queries still egress through the WireGuard tunnel.
        applyDnsRedirect(getDnscryptPort(context));
    }

    private void stopLocalDnsInterception() {
        if (dnsRedirectApplied) {
            removeDnsRedirect();
            dnsRedirectApplied = false;
        }
    }

    private void applyDnsRedirect(int dnscryptPort) {
        String uid = String.valueOf(Process.myUid());
        List<String> commands = new ArrayList<>();
        // Delete first so repeated starts do not stack duplicate rules.
        for (String tableTool : new String[]{"iptables", "ip6tables"}) {
            for (String protocol : new String[]{"udp", "tcp"}) {
                commands.add(tableTool + " -t nat -D OUTPUT -p " + protocol
                        + " --dport 53 -j REDIRECT --to-ports " + dnscryptPort + " 2>/dev/null");
                commands.add(tableTool + " -t nat -D OUTPUT -p " + protocol
                        + " --dport 53 -m owner --uid-owner " + uid + " -j RETURN 2>/dev/null");
            }
        }
        for (String tableTool : new String[]{"iptables", "ip6tables"}) {
            for (String protocol : new String[]{"udp", "tcp"}) {
                commands.add(tableTool + " -t nat -A OUTPUT -p " + protocol
                        + " --dport 53 -m owner --uid-owner " + uid + " -j RETURN");
                commands.add(tableTool + " -t nat -A OUTPUT -p " + protocol
                        + " --dport 53 -j REDIRECT --to-ports " + dnscryptPort);
            }
        }
        Shell.SU.run(commands);
        dnsRedirectApplied = true;
        logi("WireGuard DNS redirect applied (port 53 -> " + dnscryptPort + ")");
    }

    private void removeDnsRedirect() {
        try {
            int dnscryptPort = getDnscryptPort(App.getInstance().getApplicationContext());
            String uid = String.valueOf(Process.myUid());
            List<String> commands = new ArrayList<>();
            for (String tableTool : new String[]{"iptables", "ip6tables"}) {
                for (String protocol : new String[]{"udp", "tcp"}) {
                    commands.add(tableTool + " -t nat -D OUTPUT -p " + protocol
                            + " --dport 53 -j REDIRECT --to-ports " + dnscryptPort);
                    commands.add(tableTool + " -t nat -D OUTPUT -p " + protocol
                            + " --dport 53 -m owner --uid-owner " + uid + " -j RETURN");
                }
            }
            Shell.SU.run(commands);
            logi("WireGuard DNS redirect removed");
        } catch (Exception e) {
            logw("WireGuard DNS redirect removal failed", e);
        }
    }

    private Backend getOrCreateBackend(Context context) {
        Backend local = backend;
        if (local == null) {
            synchronized (lock) {
                local = backend;
                if (local == null) {
                    local = new GoBackend(context.getApplicationContext());
                    backend = local;
                }
            }
        }
        return local;
    }

    private File getProfilesDir(Context context) {
        PathVars pathVars = App.getInstance().getDaggerComponent().getPathVars().get();
        return new File(pathVars.getWireguardProfilesDirPath());
    }

    private File getProfileFile(Context context, String profileName) {
        return new File(getProfilesDir(context), profileName + ".conf");
    }

    private File getLegacyConfigFile(Context context) {
        PathVars pathVars = App.getInstance().getDaggerComponent().getPathVars().get();
        return new File(pathVars.getWireguardConfPath());
    }

    private File getActiveConfigFile(Context context) {
        String selected = getSelectedProfile(context);
        File profileFile = getProfileFile(context, selected);
        if (profileFile.isFile()) {
            return profileFile;
        }
        if (TUNNEL_NAME.equals(selected)) {
            File legacy = getLegacyConfigFile(context);
            if (legacy.isFile()) {
                return legacy;
            }
        }
        return profileFile;
    }

    private Config loadConfig(Context context) throws IOException, BadConfigException {
        try (InputStream in = new FileInputStream(getActiveConfigFile(context))) {
            return Config.parse(in);
        }
    }

    private void updateInfoCache(String profileName, Config config) {
        try {
            int peerCount = config.getPeers().size();
            infoProfile = profileName;
            infoCache = profileName + " · " + peerCount + " peer(s)";
        } catch (Exception e) {
            logw("WireGuard updateInfoCache failed", e);
            infoProfile = profileName;
            infoCache = profileName;
        }
    }

    private void saveEnabledPref(Context context, boolean enabled) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        preferences.edit().putBoolean(WIREGUARD_ENABLED, enabled).apply();
    }

    private static boolean isZip(byte[] data) {
        return data.length >= 4
                && data[0] == 'P' && data[1] == 'K'
                && data[2] == 3 && data[3] == 4;
    }

    private static String sanitizeProfileName(String displayName) {
        String base = displayName != null ? displayName : "";
        int slash = Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\'));
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        String lower = base.toLowerCase(Locale.US);
        if (lower.endsWith(".conf")) {
            base = base.substring(0, base.length() - 5);
        } else if (lower.endsWith(".zip")) {
            base = base.substring(0, base.length() - 4);
        }
        base = base.replaceAll("[^A-Za-z0-9._-]", "_");
        while (base.startsWith(".")) {
            base = base.substring(1);
        }
        base = base.trim();
        if (base.isEmpty()) {
            base = "profile";
        }
        if (base.length() > MAX_PROFILE_NAME_LENGTH) {
            base = base.substring(0, MAX_PROFILE_NAME_LENGTH);
        }
        return base;
    }

    private static String profileNameOfFile(File file) {
        String name = file.getName();
        if (name.toLowerCase(Locale.US).endsWith(".conf")) {
            name = name.substring(0, name.length() - 5);
        }
        return name;
    }

    private byte[] readAllLimited(InputStream inputStream, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        int total = 0;
        while ((read = inputStream.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IllegalArgumentException("WireGuard configuration is too large");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
