// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.content.Context;
import android.text.TextUtils;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

/**
 * Android runtime facade for Desktop Mokagram::Streamer.
 */
public final class StreamerMode {
    private StreamerMode() {
    }

    public static boolean isEnabled() {
        return MokagramSettings.getBool("streamer.enabled");
    }

    public static boolean isActive(StreamerPolicy.Field field) {
        return StreamerPolicy.isActive(
                MokagramSettings.getBool("streamer.enabled"),
                MokagramSettings.getBool(StreamerPolicy.keyFor(field)));
    }

    public static boolean isCaptureHidden() {
        return isEnabled() && MokagramSettings.getBool("streamer.capture");
    }

    public static boolean isSelf(int account, long userId) {
        return userId != 0 && userId == UserConfig.getInstance(account).getClientUserId();
    }

    public static String mask(StreamerPolicy.Field field, String real) {
        return StreamerPolicy.mask(field, real);
    }

    public static String maskIfActive(StreamerPolicy.Field field, String real) {
        if (!isActive(field) || TextUtils.isEmpty(real)) {
            return real == null ? "" : real;
        }
        return StreamerPolicy.mask(field, real);
    }

    public static String maskSelfIfActive(int account, long userId, StreamerPolicy.Field field, String real) {
        if (!isSelf(account, userId)) {
            return real == null ? "" : real;
        }
        return maskIfActive(field, real);
    }

    public static String maskSelfUrlIfActive(int account, TLRPC.User user, String url) {
        if (!isActive(StreamerPolicy.Field.LINK) || user == null || !user.self || TextUtils.isEmpty(url)) {
            return url == null ? "" : url;
        }
        return StreamerPolicy.maskUrl(url);
    }

    public static boolean isCopyBlocked(StreamerPolicy.Field field) {
        return StreamerPolicy.isCopyBlocked(isActive(field), MokagramSettings.getInt("streamer.copy"));
    }

    public static boolean checkCopyAllowed(Context context, StreamerPolicy.Field field) {
        if (!isCopyBlocked(field)) {
            return true;
        }
        final Context ctx = context != null ? context : ApplicationLoader.applicationContext;
        if (ctx != null) {
            AndroidUtilities.runOnUIThread(() -> Toast.makeText(
                    ctx,
                    LocaleController.getString(R.string.MokaStreamerCopyBlocked),
                    Toast.LENGTH_SHORT).show());
        }
        return false;
    }

    public static String forCopy(StreamerPolicy.Field field, String real) {
        return StreamerPolicy.forCopy(
                isActive(field),
                MokagramSettings.getInt("streamer.copy"),
                field,
                real);
    }

    public static boolean copyText(Context context, StreamerPolicy.Field field, String real) {
        if (!checkCopyAllowed(context, field)) {
            return false;
        }
        AndroidUtilities.addToClipboard(forCopy(field, real));
        return true;
    }
}
