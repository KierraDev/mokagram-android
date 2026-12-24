// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.tl.TL_account;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

public final class MokagramSettings {
    private static final String KEY_UNKNOWN_JSON = "moka.unknown_values";
    private static final String KEY_BACKUP_MOKASET = "moka.backup_mokaset";
    private static final String KEY_READ_EXCEPTIONS = "ghost.read_exceptions";

    public interface Listener {
        void onSettingChanged(String key);
    }

    private static final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private static final Set<Long> readNowBypass = Collections.synchronizedSet(new HashSet<>());

    private MokagramSettings() {
    }

    private static volatile SharedPreferences cachedPreferences;

    private static SharedPreferences preferences() {
        SharedPreferences store = cachedPreferences;
        if (store == null) {
            store = ApplicationLoader.applicationContext.getSharedPreferences("mokagram", Context.MODE_PRIVATE);
            cachedPreferences = store;
        }
        return store;
    }

    public static void addListener(Listener listener) {
        if (listener != null) {
            listeners.addIfAbsent(listener);
        }
    }

    public static void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    private static void notifyChanged(String key) {
        for (Listener listener : listeners) {
            listener.onSettingChanged(key);
        }
    }

    public static boolean get(String key, boolean fallback) {
        return preferences().getBoolean(key, fallback);
    }

    public static boolean getBool(String key, boolean fallback) {
        return preferences().getBoolean(key, fallback);
    }

    public static boolean getBool(String key) {
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        boolean def = (entry != null && entry.defaultValue instanceof Boolean) ? (Boolean) entry.defaultValue : false;
        return preferences().getBoolean(key, def);
    }

    public static int getInt(String key, int fallback) {
        return preferences().getInt(key, fallback);
    }

    public static int getInt(String key) {
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        int def = (entry != null && entry.defaultValue instanceof Integer) ? (Integer) entry.defaultValue : 0;
        return preferences().getInt(key, def);
    }

    public static String getString(String key, String fallback) {
        if ("ghost.schedule_from".equals(key) || "ghost.schedule_to".equals(key) || "ghost.exceptions".equals(key)) {
            return getString(key);
        }
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        String def = (entry != null && entry.defaultValue instanceof String) ? (String) entry.defaultValue : fallback;
        String res = preferences().getString(key, def);
        return res != null ? res : (fallback != null ? fallback : "");
    }

    public static String getString(String key) {
        if ("ghost.schedule_from".equals(key)) {
            int mins = minute(key, 23 * 60);
            return String.format(Locale.US, "%02d:%02d", mins / 60, mins % 60);
        }
        if ("ghost.schedule_to".equals(key)) {
            int mins = minute(key, 7 * 60);
            return String.format(Locale.US, "%02d:%02d", mins / 60, mins % 60);
        }
        if ("ghost.exceptions".equals(key)) {
            Set<String> set = preferences().getStringSet(KEY_READ_EXCEPTIONS, Collections.emptySet());
            List<String> sorted = new ArrayList<>(set);
            Collections.sort(sorted);
            return TextUtils.join(",", sorted);
        }
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        String def = (entry != null && entry.defaultValue instanceof String) ? (String) entry.defaultValue : "";
        return preferences().getString(key, def);
    }

    public static void set(String key, boolean value) {
        setBool(key, value);
    }

    public static void setBool(String key, boolean value) {
        boolean wasOnlineHidden = hides(GhostPolicy.Event.ONLINE);
        preferences().edit().putBoolean(key, value).apply();
        if (!wasOnlineHidden && hides(GhostPolicy.Event.ONLINE) && get("ghost.offline_on_enable", true)) {
            sendOffline();
        }
        notifyChanged(key);
    }

    public static void setInt(String key, int value) {
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        if (entry != null && entry.kind == MokagramSettingsRegistry.Kind.INT) {
            if (value < entry.minValue || value > entry.maxValue) {
                value = Math.max(entry.minValue, Math.min(entry.maxValue, value));
            }
        } else if (entry != null && entry.kind == MokagramSettingsRegistry.Kind.CHOICE) {
            if (value < 0 || value >= entry.choiceRes.length) {
                return;
            }
        }
        preferences().edit().putInt(key, value).apply();
        notifyChanged(key);
    }

    public static void setString(String key, String value) {
        String safe = value == null ? "" : value;
        if ("ghost.schedule_from".equals(key) || "ghost.schedule_to".equals(key)) {
            int fallback = "ghost.schedule_from".equals(key) ? 23 * 60 : 7 * 60;
            int mins = MokagramPresetCodec.parseMinutes(safe, fallback);
            setMinute(key, mins);
            return;
        }
        if ("ghost.exceptions".equals(key)) {
            Set<String> ids = new HashSet<>();
            for (String part : safe.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    try {
                        Long.parseLong(trimmed);
                        ids.add(trimmed);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            preferences().edit().putStringSet(KEY_READ_EXCEPTIONS, ids).apply();
            notifyChanged(key);
            return;
        }
        preferences().edit().putString(key, safe).apply();
        notifyChanged(key);
    }

    public static int minute(String key, int fallback) {
        return preferences().getInt(key, fallback);
    }

    public static void setMinute(String key, int value) {
        if (value < 0 || value >= 1440) {
            throw new IllegalArgumentException("Time must be minutes since midnight");
        }
        preferences().edit().putInt(key, value).apply();
        notifyChanged(key);
    }

    public static boolean isChanged(String key) {
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        if (entry == null || entry.kind == MokagramSettingsRegistry.Kind.ACTION) {
            return false;
        }
        Object cur = currentBoxed(entry);
        return !Objects.equals(cur, entry.defaultValue);
    }

    public static boolean isSectionChanged(String categoryId, String sectionId) {
        for (MokagramSettingsRegistry.Entry e : MokagramSettingsRegistry.entries()) {
            if (e.category.equals(categoryId) && e.sectionId.equals(sectionId) && !e.hidden && isChanged(e.key)) {
                return true;
            }
        }
        return false;
    }

    public static void reset(String key) {
        MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(key);
        if (entry == null || entry.kind == MokagramSettingsRegistry.Kind.ACTION) {
            return;
        }
        if ("ghost.schedule_from".equals(key) || "ghost.schedule_to".equals(key)) {
            setString(key, (String) entry.defaultValue);
            return;
        }
        if ("ghost.exceptions".equals(key)) {
            setString(key, "");
            return;
        }
        switch (entry.kind) {
            case BOOL:
                setBool(key, (Boolean) entry.defaultValue);
                break;
            case INT:
            case CHOICE:
                setInt(key, (Integer) entry.defaultValue);
                break;
            case STRING:
            case COLOR:
                setString(key, (String) entry.defaultValue);
                break;
            default:
                break;
        }
    }

    public static void resetSection(String categoryId, String sectionId) {
        for (MokagramSettingsRegistry.Entry e : MokagramSettingsRegistry.entries()) {
            if (e.category.equals(categoryId) && e.sectionId.equals(sectionId) && e.kind != MokagramSettingsRegistry.Kind.ACTION) {
                reset(e.key);
            }
        }
    }

    public static void resetAll() {
        for (MokagramSettingsRegistry.Entry e : MokagramSettingsRegistry.entries()) {
            if (e.kind != MokagramSettingsRegistry.Kind.ACTION) {
                reset(e.key);
            }
        }
        preferences().edit().remove(KEY_UNKNOWN_JSON).apply();
        notifyChanged("*");
    }

    private static Object currentBoxed(MokagramSettingsRegistry.Entry entry) {
        switch (entry.kind) {
            case BOOL:
                return getBool(entry.key);
            case INT:
            case CHOICE:
                return getInt(entry.key);
            case STRING:
            case COLOR:
                return getString(entry.key);
            default:
                return entry.defaultValue;
        }
    }

    private static Map<String, Object> snapshotCurrentValues() {
        Map<String, Object> current = new LinkedHashMap<>();
        for (MokagramSettingsRegistry.Entry entry : MokagramSettingsRegistry.entries()) {
            if (entry.kind != MokagramSettingsRegistry.Kind.ACTION) {
                current.put(entry.key, currentBoxed(entry));
            }
        }
        return current;
    }

    private static Map<String, Object> loadUnknownValues() {
        String raw = preferences().getString(KEY_UNKNOWN_JSON, "");
        if (raw == null || raw.isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return MokagramJson.parseObject(raw);
        } catch (IllegalArgumentException ignored) {
            return new LinkedHashMap<>();
        }
    }

    public static String exportMokaset() {
        return MokagramPresetCodec.exportJson(
            snapshotCurrentValues(),
            MokagramSettingsRegistry.entries(),
            loadUnknownValues()
        );
    }

    public static MokagramPresetCodec.ParseResult previewMokaset(String json) {
        return MokagramPresetCodec.previewImport(json, snapshotCurrentValues());
    }

    public static MokagramPresetCodec.ParseResult importMokaset(String json) {
        MokagramPresetCodec.ParseResult result = previewMokaset(json);
        if (!result.ok) {
            return result;
        }
        // Snapshot current settings before applying imported preset.
        String backup = exportMokaset();
        preferences().edit().putString(KEY_BACKUP_MOKASET, backup).apply();

        boolean wasOnlineHidden = hides(GhostPolicy.Event.ONLINE);
        for (Map.Entry<String, Object> kv : result.validKnown.entrySet()) {
            MokagramSettingsRegistry.Entry entry = MokagramSettingsRegistry.find(kv.getKey());
            if (entry == null) {
                continue;
            }
            Object v = kv.getValue();
            switch (entry.kind) {
                case BOOL:
                    preferences().edit().putBoolean(entry.key, (Boolean) v).apply();
                    notifyChanged(entry.key);
                    break;
                case INT:
                case CHOICE:
                    preferences().edit().putInt(entry.key, (Integer) v).apply();
                    notifyChanged(entry.key);
                    break;
                case STRING:
                case COLOR:
                    setString(entry.key, (String) v);
                    break;
                default:
                    break;
            }
        }
        if (!result.unknownValues.isEmpty()) {
            Map<String, Object> mergedUnknown = loadUnknownValues();
            mergedUnknown.putAll(result.unknownValues);
            preferences().edit().putString(KEY_UNKNOWN_JSON, MokagramJson.stringify(mergedUnknown, false)).apply();
        }
        if (!wasOnlineHidden && hides(GhostPolicy.Event.ONLINE) && get("ghost.offline_on_enable", true)) {
            sendOffline();
        }
        notifyChanged("*");
        return result;
    }

    public static boolean hides(GhostPolicy.Event event) {
        boolean enabled = get("ghost.enabled", false);
        boolean useSchedule = get("ghost.schedule", false);
        if (!enabled && !useSchedule) return false;
        String suffix;
        switch (event) {
            case READ: suffix = "read"; break;
            case ONLINE: suffix = "online"; break;
            case TYPING: suffix = "typing"; break;
            case STORY: suffix = "stories"; break;
            default: throw new IllegalArgumentException();
        }
        boolean scheduled = false;
        if (useSchedule) {
            Calendar now = Calendar.getInstance();
            scheduled = GhostPolicy.insideSchedule(
                    now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE),
                    minute("ghost.schedule_from", 23 * 60), minute("ghost.schedule_to", 7 * 60));
        }
        return GhostPolicy.hides(enabled, enabled && get("ghost." + suffix, true),
                scheduled, scheduled && get("ghost.sched_" + suffix, event != GhostPolicy.Event.STORY));
    }

    public static void sendOffline() {
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                TL_account.updateStatus request = new TL_account.updateStatus();
                request.offline = true;
                ConnectionsManager.getInstance(account).sendRequest(request, null);
            }
        }
    }

    public static boolean isReadException(long dialogId) {
        return preferences().getStringSet(KEY_READ_EXCEPTIONS, Collections.emptySet()).contains(Long.toString(dialogId));
    }

    public static boolean toggleReadException(long dialogId) {
        Set<String> set = new HashSet<>(preferences().getStringSet(KEY_READ_EXCEPTIONS, Collections.emptySet()));
        String key = Long.toString(dialogId);
        boolean added = set.add(key);
        if (!added) {
            set.remove(key);
        }
        preferences().edit().putStringSet(KEY_READ_EXCEPTIONS, set).apply();
        notifyChanged("ghost.exceptions");
        return added;
    }

    public static List<Long> getReadExceptions() {
        Set<String> set = preferences().getStringSet(KEY_READ_EXCEPTIONS, Collections.emptySet());
        List<Long> ids = new ArrayList<>(set.size());
        for (String s : set) {
            try {
                ids.add(Long.parseLong(s));
            } catch (NumberFormatException ignored) {
            }
        }
        Collections.sort(ids);
        return ids;
    }

    public static void clearReadExceptions() {
        preferences().edit().putStringSet(KEY_READ_EXCEPTIONS, Collections.emptySet()).apply();
        notifyChanged("ghost.exceptions");
    }

    public static boolean hidesRead(long dialogId) {
        return hides(GhostPolicy.Event.READ) && !isReadException(dialogId) && !readNowBypass.contains(dialogId);
    }

    public static void readNow(int account, long dialogId, int maxId) {
        readNowBypass.add(dialogId);
        int maxDate = DialogObject.isEncryptedDialog(dialogId)
                ? ConnectionsManager.getInstance(account).getCurrentTime()
                : 0;
        MessagesController controller = MessagesController.getInstance(account);
        controller.markDialogAsRead(dialogId, maxId, maxId, maxDate, false, 0, 0, true, 0);
        AndroidUtilities.runOnUIThread(() -> readNowBypass.remove(dialogId), 6000);
    }
}
