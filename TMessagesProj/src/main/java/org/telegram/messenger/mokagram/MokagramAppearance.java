// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;

/**
 * Custom chat bubble radius, outgoing/incoming bubble colors, and text color overrides.
 */
public final class MokagramAppearance {
    private MokagramAppearance() {
    }

    public static void syncBubbleRadiusFromSettings() {
        int configured = MokagramSettings.getInt("look.round_bubbles");
        if (configured >= 6 && configured <= 28 && SharedConfig.bubbleRadius != configured) {
            SharedConfig.bubbleRadius = configured;
            try {
                SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
                editor.putInt("bubbleRadius", configured);
                editor.apply();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void onSettingChanged(String key) {
        if ("look.round_bubbles".equals(key)) {
            syncBubbleRadiusFromSettings();
            AndroidUtilities.runOnUIThread(() -> Theme.applyChatTheme(false, true));
        } else if ("bubbles.enabled".equals(key)
                || "look.bubble_out_bg".equals(key)
                || "look.bubble_out_text".equals(key)
                || "look.bubble_in_bg".equals(key)
                || "look.bubble_in_text".equals(key)) {
            AndroidUtilities.runOnUIThread(() -> Theme.applyChatTheme(false, true));
        }
    }

    public static Integer overrideChatColor(int key) {
        if (!MokagramSettings.getBool("bubbles.enabled")) {
            return null;
        }
        if (key == Theme.key_chat_outBubble
                || key == Theme.key_chat_outBubbleGradient1
                || key == Theme.key_chat_outBubbleGradient2
                || key == Theme.key_chat_outBubbleGradient3) {
            return parseColorSetting("look.bubble_out_bg");
        }
        if (key == Theme.key_chat_outBubbleSelected) {
            Integer base = parseColorSetting("look.bubble_out_bg");
            return base != null ? shiftLighter(base, 0.12f) : null;
        }
        if (key == Theme.key_chat_outBubbleShadow) {
            Integer base = parseColorSetting("look.bubble_out_bg");
            return base != null ? shadowColor(base) : null;
        }
        if (key == Theme.key_chat_outBubbleShadowSelected) {
            Integer base = parseColorSetting("look.bubble_out_bg");
            return base != null ? shadowColor(shiftLighter(base, 0.12f)) : null;
        }
        if (key == Theme.key_chat_inBubble) {
            return parseColorSetting("look.bubble_in_bg");
        }
        if (key == Theme.key_chat_inBubbleSelected) {
            Integer base = parseColorSetting("look.bubble_in_bg");
            return base != null ? shiftLighter(base, 0.12f) : null;
        }
        if (key == Theme.key_chat_inBubbleShadow) {
            Integer base = parseColorSetting("look.bubble_in_bg");
            return base != null ? shadowColor(base) : null;
        }
        if (key == Theme.key_chat_inBubbleShadowSelected) {
            Integer base = parseColorSetting("look.bubble_in_bg");
            return base != null ? shadowColor(shiftLighter(base, 0.12f)) : null;
        }
        if (key == Theme.key_chat_messageTextOut) {
            return parseColorSetting("look.bubble_out_text");
        }
        if (key == Theme.key_chat_messageTextIn) {
            return parseColorSetting("look.bubble_in_text");
        }
        return null;
    }

    public static Integer parseColorSetting(String key) {
        String raw = MokagramSettings.getString(key).trim();
        if (TextUtils.isEmpty(raw)) {
            return null;
        }
        try {
            String hex = raw.startsWith("#") ? raw : ("#" + raw);
            return Color.parseColor(hex);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static int shiftLighter(int color, float amount) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.min(1f, hsv[2] + (1f - hsv[2]) * amount);
        return Color.HSVToColor(Color.alpha(color), hsv);
    }

    private static int shadowColor(int color) {
        int r = (int) (Color.red(color) * 0.66f);
        int g = (int) (Color.green(color) * 0.66f);
        int b = (int) (Color.blue(color) * 0.66f);
        return Color.argb(60, r, g, b);
    }
}
