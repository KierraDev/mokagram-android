// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.text.TextUtils;

import org.telegram.messenger.ContactsController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1-click Private Mode matching Desktop PrivacyLock: saves previous privacy options per account
 * and allows locking or restoring them without touching always/never exceptions.
 */
public final class PrivacyLockController {
    private static final String KEY_BACKUP = "privacy.lock_backup";
    private static final String KEY_SELECTION = "privacy.lock_selection";

    public static final class LockRow {
        public final int privacyType;
        public final int targetOption;
        public final String titleRes;
        public final boolean preset;

        LockRow(int privacyType, int targetOption, String titleRes, boolean preset) {
            this.privacyType = privacyType;
            this.targetOption = targetOption;
            this.titleRes = titleRes;
            this.preset = preset;
        }
    }

    public static final LockRow[] ROWS = new LockRow[]{
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_PHONE, PrivacyRulesHelper.OPT_NOBODY, "MokaLockPhone", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_ADDED_BY_PHONE, PrivacyRulesHelper.OPT_CONTACTS, "MokaLockAddedByPhone", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN, PrivacyRulesHelper.OPT_NOBODY, "MokaLockLastSeen", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_INVITE, PrivacyRulesHelper.OPT_NOBODY, "MokaLockInvites", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_P2P, PrivacyRulesHelper.OPT_NOBODY, "MokaLockP2p", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_CALLS, PrivacyRulesHelper.OPT_CONTACTS, "MokaLockCalls", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_PHOTO, PrivacyRulesHelper.OPT_CONTACTS, "MokaLockPhoto", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_BIO, PrivacyRulesHelper.OPT_CONTACTS, "MokaLockBio", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_BIRTHDAY, PrivacyRulesHelper.OPT_CONTACTS, "MokaLockBirthday", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_FORWARDS, PrivacyRulesHelper.OPT_NOBODY, "MokaLockForwards", true),
        new LockRow(ContactsController.PRIVACY_RULES_TYPE_VOICE_MESSAGES, PrivacyRulesHelper.OPT_CONTACTS, "MokaLockVoices", false)
    };

    private PrivacyLockController() {
    }

    private static String accountKey(int account) {
        return Long.toString(UserConfig.getInstance(account).getClientUserId());
    }

    private static Map<String, Object> readRoot() {
        String raw = MokagramSettings.getString(KEY_BACKUP);
        if (TextUtils.isEmpty(raw)) {
            return new LinkedHashMap<>();
        }
        try {
            return new LinkedHashMap<>(MokagramJson.parseObject(raw));
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> backupForAccount(int account) {
        Object val = readRoot().get(accountKey(account));
        if (val instanceof Map) {
            return new LinkedHashMap<>((Map<String, Object>) val);
        }
        return new LinkedHashMap<>();
    }

    private static void saveBackupForAccount(int account, Map<String, Object> accMap) {
        Map<String, Object> root = readRoot();
        String ak = accountKey(account);
        if (accMap == null || accMap.isEmpty()) {
            root.remove(ak);
        } else {
            root.put(ak, accMap);
        }
        MokagramSettings.setString(KEY_BACKUP, root.isEmpty() ? "" : MokagramJson.stringify(root, false));
    }

    public static boolean isLocked(int account) {
        return !backupForAccount(account).isEmpty();
    }

    public static boolean[] loadSelection() {
        boolean[] out = new boolean[ROWS.length];
        String saved = MokagramSettings.getString(KEY_SELECTION);
        if (TextUtils.isEmpty(saved)) {
            for (int i = 0; i < ROWS.length; i++) {
                out[i] = ROWS[i].preset;
            }
            return out;
        }
        if ("-1".equals(saved)) {
            return out;
        }
        for (String part : saved.split(",")) {
            try {
                int idx = Integer.parseInt(part.trim());
                if (idx >= 0 && idx < out.length) {
                    out[idx] = true;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static void saveSelection(boolean[] selection) {
        if (selection == null) {
            return;
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < ROWS.length && i < selection.length; i++) {
            if (selection[i]) {
                parts.add(Integer.toString(i));
            }
        }
        MokagramSettings.setString(KEY_SELECTION, parts.isEmpty() ? "-1" : TextUtils.join(",", parts));
    }

    public static int lock(int account, boolean[] selection) {
        saveSelection(selection);
        int count = 0;
        for (int i = 0; i < ROWS.length && i < selection.length; i++) {
            if (!selection[i]) {
                continue;
            }
            count++;
            LockRow row = ROWS[i];
            applyRule(account, row.privacyType, row.targetOption, true);
        }
        return count;
    }

    public static void restore(int account) {
        Map<String, Object> backup = backupForAccount(account);
        for (Map.Entry<String, Object> e : backup.entrySet()) {
            try {
                int type = Integer.parseInt(e.getKey());
                int option = e.getValue() instanceof Number
                    ? ((Number) e.getValue()).intValue()
                    : PrivacyRulesHelper.OPT_CONTACTS;
                applyRule(account, type, option, false);
            } catch (Exception ignored) {
            }
        }
        saveBackupForAccount(account, null);
    }

    private static void applyRule(int account, int privacyType, int targetOption, boolean remember) {
        PrivacyRulesHelper.fetch(account, privacyType, rules -> {
            if (remember) {
                Map<String, Object> accBackup = backupForAccount(account);
                String id = Integer.toString(privacyType);
                if (!accBackup.containsKey(id)) {
                    accBackup.put(id, PrivacyRulesHelper.baseOption(rules));
                    saveBackupForAccount(account, accBackup);
                }
            }
            if (rules != null && PrivacyRulesHelper.baseOption(rules) == targetOption) {
                return;
            }
            ArrayList<TLRPC.InputPrivacyRule> next = PrivacyRulesHelper.convertRules(account, rules, targetOption, 0);
            PrivacyRulesHelper.save(account, privacyType, next, null);
        });
    }
}
