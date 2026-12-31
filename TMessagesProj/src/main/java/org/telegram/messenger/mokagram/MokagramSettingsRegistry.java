// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java single registry of mokaGram settings matching Desktop Mokagram::Settings.
 * UI layers resolve localized text through Android resources via *Key fields.
 */
public final class MokagramSettingsRegistry {
    private MokagramSettingsRegistry() {
    }

    public enum Kind {
        BOOL,
        INT,
        CHOICE,
        STRING,
        COLOR,
        ACTION
    }

    public static final String CAT_IMPORTANT = "important";
    public static final String CAT_PLUGINS = "plugins";
    public static final String CAT_LOOK = "look";
    public static final String CAT_PRIVACY = "privacy";
    public static final String CAT_SECURITY = "security";
    public static final String CAT_HISTORY = "history";
    public static final String CAT_CHATS = "chats";
    public static final String CAT_MUSIC = "music";
    public static final String CAT_SYSTEM = "system";
    public static final String CAT_TOOLS = "tools";
    public static final String CAT_COMMANDS = "commands";

    public static final class CategoryMeta {
        public final String id;
        public final String titleRes;
        public final String altEmoji;
        public final int accentColor;
        public final boolean availableOnAndroid;

        CategoryMeta(String id, String titleRes, String altEmoji, int accentColor, boolean availableOnAndroid) {
            this.id = id;
            this.titleRes = titleRes;
            this.altEmoji = altEmoji;
            this.accentColor = accentColor;
            this.availableOnAndroid = availableOnAndroid;
        }
    }

    public static final class Entry {
        public final String key;
        public final String category;
        public final String sectionId;
        public final String sectionTitleRes;
        public final String sectionNoteRes;
        public final String sectionIcon;
        public final String titleRes;
        public final String descriptionRes;
        public final String example;
        public final String icon;
        public final String altEmoji;
        public final int plateColor;
        public final Kind kind;
        public final Object defaultValue;
        public final int minValue;
        public final int maxValue;
        public final String[] choiceRes;
        public final String dependsOn;
        public final boolean requiresRestart;
        public final boolean hidden;
        public final boolean availableOnAndroid;

        Entry(Builder b) {
            this.key = b.key;
            this.category = b.category;
            this.sectionId = b.sectionId;
            this.sectionTitleRes = b.sectionTitleRes;
            this.sectionNoteRes = b.sectionNoteRes;
            this.sectionIcon = b.sectionIcon;
            this.titleRes = b.titleRes;
            this.descriptionRes = b.descriptionRes;
            this.example = b.example;
            this.icon = b.icon;
            this.altEmoji = b.altEmoji;
            this.plateColor = b.plateColor;
            this.kind = b.kind;
            this.defaultValue = b.defaultValue;
            this.minValue = b.minValue;
            this.maxValue = b.maxValue;
            this.choiceRes = b.choiceRes;
            this.dependsOn = b.dependsOn;
            this.requiresRestart = b.requiresRestart;
            this.hidden = b.hidden;
            this.availableOnAndroid = b.availableOnAndroid;
        }
    }

    private static final class Builder {
        String key;
        String category;
        String sectionId;
        String sectionTitleRes;
        String sectionNoteRes = "";
        String sectionIcon = "settings";
        String titleRes;
        String descriptionRes = "";
        String example = "";
        String icon = "settings";
        String altEmoji = "";
        int plateColor = 0xff0a84ff;
        Kind kind = Kind.BOOL;
        Object defaultValue = Boolean.FALSE;
        int minValue = 0;
        int maxValue = 100;
        String[] choiceRes = new String[0];
        String dependsOn = "";
        boolean requiresRestart = false;
        boolean hidden = false;
        boolean availableOnAndroid = true;

        Builder(String key, String category, String sectionId, String sectionTitleRes, String titleRes) {
            this.key = key;
            this.category = category;
            this.sectionId = sectionId;
            this.sectionTitleRes = sectionTitleRes;
            this.titleRes = titleRes;
        }

        Builder desc(String v) { this.descriptionRes = v; return this; }
        Builder note(String v) { this.sectionNoteRes = v; return this; }
        Builder example(String v) { this.example = v; return this; }
        Builder alt(String emoji, int color) { this.altEmoji = emoji; this.plateColor = color; return this; }
        Builder boolVal(boolean v) { this.kind = Kind.BOOL; this.defaultValue = v; return this; }
        Builder intVal(int v, int min, int max) { this.kind = Kind.INT; this.defaultValue = v; this.minValue = min; this.maxValue = max; return this; }
        Builder choiceVal(int v, String... res) { this.kind = Kind.CHOICE; this.defaultValue = v; this.choiceRes = res; return this; }
        Builder stringVal(String v) { this.kind = Kind.STRING; this.defaultValue = v; return this; }
        Builder colorVal(String v) { this.kind = Kind.COLOR; this.defaultValue = v; return this; }
        Builder actionVal(String defaultLabelRes) { this.kind = Kind.ACTION; this.defaultValue = defaultLabelRes; return this; }
        Builder dependsOn(String k) { this.dependsOn = k; return this; }
        Builder restart() { this.requiresRestart = true; return this; }
        Builder hidden() { this.hidden = true; return this; }
        Builder pendingAndroid() { this.availableOnAndroid = false; return this; }
    }

    private static final List<CategoryMeta> CATEGORIES;
    private static final List<Entry> ENTRIES;
    private static final Map<String, Entry> BY_KEY;

    static {
        List<CategoryMeta> cats = new ArrayList<>();
        cats.add(new CategoryMeta(CAT_IMPORTANT, "MokaCatImportant", "⚠️", 0xffff3b30, true));
        cats.add(new CategoryMeta(CAT_PLUGINS, "MokaCatPlugins", "🧩", 0xffff9f0a, true));
        cats.add(new CategoryMeta(CAT_LOOK, "MokaCatLook", "🎨", 0xffff375f, true));
        cats.add(new CategoryMeta(CAT_PRIVACY, "MokaCatPrivacy", "👻", 0xff34c759, true));
        cats.add(new CategoryMeta(CAT_SECURITY, "MokaCatSecurity", "🛡", 0xff30d158, true));
        cats.add(new CategoryMeta(CAT_HISTORY, "MokaCatHistory", "🗑", 0xffff453a, true));
        cats.add(new CategoryMeta(CAT_CHATS, "MokaCatChats", "💬", 0xff0a84ff, true));
        cats.add(new CategoryMeta(CAT_MUSIC, "MokaCatMusic", "🎵", 0xffbf5af2, true));
        cats.add(new CategoryMeta(CAT_SYSTEM, "MokaCatSystem", "⚙️", 0xff8e8e93, true));
        cats.add(new CategoryMeta(CAT_TOOLS, "MokaCatTools", "🔧", 0xff64d2ff, true));
        cats.add(new CategoryMeta(CAT_COMMANDS, "MokaCatCommands", "⌨️", 0xff5e5ce6, true));
        CATEGORIES = Collections.unmodifiableList(cats);

        List<Entry> list = new ArrayList<>();

        // --- PRIVACY: Ghost Mode (active on Android) ---
        list.add(new Entry(new Builder("ghost.enabled", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostMode")
            .desc("MokaGhostEnabledDesc")
            .note("MokaGhostSectionNote")
            .alt("👻", 0xff34c759)
            .boolVal(false)));
        list.add(new Entry(new Builder("ghost.read", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostDontRead")
            .desc("MokaGhostDontReadDesc")
            .alt("✅", 0xff34c759)
            .boolVal(true)
            .dependsOn("ghost.enabled")));
        list.add(new Entry(new Builder("ghost.online", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostHideOnline")
            .desc("MokaGhostHideOnlineDesc")
            .alt("🔵", 0xff34c759)
            .boolVal(true)
            .dependsOn("ghost.enabled")));
        list.add(new Entry(new Builder("ghost.typing", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostHideTyping")
            .desc("MokaGhostHideTypingDesc")
            .alt("✏️", 0xff34c759)
            .boolVal(true)
            .dependsOn("ghost.enabled")));
        list.add(new Entry(new Builder("ghost.stories", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostHideStories")
            .desc("MokaGhostHideStoriesDesc")
            .alt("👁", 0xff34c759)
            .boolVal(true)
            .dependsOn("ghost.enabled")));
        list.add(new Entry(new Builder("ghost.offline_on_enable", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostOfflineOnEnable")
            .desc("MokaGhostOfflineOnEnableDesc")
            .alt("🔵", 0xff34c759)
            .boolVal(true)
            .dependsOn("ghost.enabled")));
        list.add(new Entry(new Builder("ghost.schedule_label", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostSchedule")
            .desc("MokaGhostScheduleDesc")
            .alt("🗓", 0xff34c759)
            .actionVal("MokaOff")));
        list.add(new Entry(new Builder("ghost.exceptions_ui", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostExceptionsTitle")
            .desc("MokaGhostExceptionsDesc")
            .alt("💬", 0xff34c759)
            .actionVal("")));

        // Hidden Ghost sub-keys (compatible with desktop .mokaset)
        list.add(new Entry(new Builder("ghost.schedule", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostSchedule")
            .boolVal(false).hidden()));
        list.add(new Entry(new Builder("ghost.sched_read", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostDontRead")
            .boolVal(true).hidden()));
        list.add(new Entry(new Builder("ghost.sched_online", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostHideOnline")
            .boolVal(true).hidden()));
        list.add(new Entry(new Builder("ghost.sched_typing", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostHideTyping")
            .boolVal(true).hidden()));
        list.add(new Entry(new Builder("ghost.sched_stories", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostHideStories")
            .boolVal(false).hidden()));
        list.add(new Entry(new Builder("ghost.schedule_from", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostScheduleFrom")
            .stringVal("23:00").hidden()));
        list.add(new Entry(new Builder("ghost.schedule_to", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostScheduleTo")
            .stringVal("07:00").hidden()));
        list.add(new Entry(new Builder("ghost.exceptions", CAT_PRIVACY, "ghost", "MokaGhostMode", "MokaGhostExceptions")
            .stringVal("").hidden()));

        // --- PRIVACY: 1-click Private Mode ---
        list.add(new Entry(new Builder("privacy.lock_all", CAT_PRIVACY, "privacy_lock", "MokaSecPrivacyLock", "MokaPrivacyLockTitle")
            .desc("MokaPrivacyLockDesc")
            .alt("🔒", 0xff34c759)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("privacy.lock_selection", CAT_PRIVACY, "privacy_lock", "MokaSecPrivacyLock", "MokaPrivacyLockTitle")
            .stringVal("").hidden()));
        list.add(new Entry(new Builder("privacy.lock_backup", CAT_PRIVACY, "privacy_lock", "MokaSecPrivacyLock", "MokaPrivacyLockTitle")
            .stringVal("").hidden()));

        // --- PRIVACY: RegDate (profile ID + registration date via @mokagent already active on Android) ---
        list.add(new Entry(new Builder("regdate.show", CAT_PRIVACY, "regdate", "MokaSecRegDate", "MokaRegDateShow")
            .desc("MokaRegDateShowDesc")
            .alt("🗓", 0xff34c759)
            .boolVal(true)));

        // --- PRIVACY: Streamer Mode ---
        list.add(new Entry(new Builder("streamer.enabled", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerEnabled")
            .desc("MokaStreamerEnabledDesc")
            .note("MokaStreamerSectionNote")
            .alt("🫣", 0xff34c759)
            .boolVal(false)));
        list.add(new Entry(new Builder("streamer.phone", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerPhone")
            .desc("MokaStreamerPhoneDesc")
            .example("+7 912 345 -> +\u2022 \u2022\u2022\u2022")
            .alt("🔒", 0xff34c759)
            .boolVal(true)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.username", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerUsername")
            .desc("MokaStreamerUsernameDesc")
            .example("@user -> @\u2022\u2022\u2022\u2022\u2022")
            .alt("👤", 0xff34c759)
            .boolVal(true)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.link", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerLink")
            .desc("MokaStreamerLinkDesc")
            .example("t.me/ecronx -> t.me/\u2022\u2022\u2022\u2022\u2022\u2022")
            .alt("🔗", 0xff34c759)
            .boolVal(true)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.id", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerId")
            .desc("MokaStreamerIdDesc")
            .alt("🪪", 0xff34c759)
            .boolVal(true)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.name", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerName")
            .desc("MokaStreamerNameDesc")
            .alt("👤", 0xff34c759)
            .boolVal(false)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.notify", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerNotify")
            .desc("MokaStreamerNotifyDesc")
            .alt("🔔", 0xff34c759)
            .boolVal(false)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.capture", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerCapture")
            .desc("MokaStreamerCaptureDesc")
            .alt("🫣", 0xff34c759)
            .boolVal(true)
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("streamer.copy", CAT_PRIVACY, "streamer", "MokaSecStreamer", "MokaStreamerCopy")
            .desc("MokaStreamerCopyDesc")
            .alt("📋", 0xff34c759)
            .choiceVal(0, "MokaStreamerCopyReal", "MokaStreamerCopyNone", "MokaStreamerCopyDots")
            .dependsOn("streamer.enabled")));
        list.add(new Entry(new Builder("privacy.strip_metadata", CAT_PRIVACY, "metadata", "MokaSecMetadata", "MokaStripMetadata")
            .desc("MokaStripMetadataDesc")
            .alt("🖼", 0xff34c759)
            .boolVal(false)));
        list.add(new Entry(new Builder("privacy.relativeLastSeen", CAT_PRIVACY, "regdate", "MokaSecRegDate", "MokaRelativeLastSeen")
            .desc("MokaRelativeLastSeenDesc")
            .alt("🕒", 0xff34c759)
            .boolVal(false)));

        // --- LOOK: Customization & Appearance ---
        list.add(new Entry(new Builder("look.hide_stories", CAT_LOOK, "look_chat_list", "MokaSecLookChatList", "MokaHideStories")
            .desc("MokaHideStoriesDesc")
            .alt("🙈", 0xffff375f)
            .boolVal(false)));
        list.add(new Entry(new Builder("look.fullNumbers", CAT_LOOK, "look_chat_list", "MokaSecLookChatList", "MokaFullNumbers")
            .desc("MokaFullNumbersDesc")
            .example("12.4K -> 12 457")
            .alt("🔢", 0xffff375f)
            .boolVal(false)));
        list.add(new Entry(new Builder("look.round_bubbles", CAT_LOOK, "look_chat", "MokaSecLookChat", "MokaLookBubbleRadius")
            .desc("MokaLookBubbleRadiusDesc")
            .alt("💬", 0xffff375f)
            .intVal(17, 6, 28)));
        list.add(new Entry(new Builder("bubbles.enabled", CAT_LOOK, "look_colors", "MokaSecLookColors", "MokaBubblesEnabled")
            .desc("MokaBubblesEnabledDesc")
            .alt("🎨", 0xffff375f)
            .boolVal(false)));
        list.add(new Entry(new Builder("look.bubble_out_bg", CAT_LOOK, "look_colors", "MokaSecLookColors", "MokaLookOutColor")
            .desc("MokaLookOutColorDesc")
            .alt("🎨", 0xffff375f)
            .colorVal("")
            .dependsOn("bubbles.enabled")));
        list.add(new Entry(new Builder("look.bubble_out_text", CAT_LOOK, "look_colors", "MokaSecLookColors", "MokaLookOutTextColor")
            .desc("MokaLookOutTextColorDesc")
            .alt("✏️", 0xffff375f)
            .colorVal("")
            .dependsOn("bubbles.enabled")));
        list.add(new Entry(new Builder("look.bubble_in_bg", CAT_LOOK, "look_colors", "MokaSecLookColors", "MokaLookInColor")
            .desc("MokaLookInColorDesc")
            .alt("🎨", 0xffff375f)
            .colorVal("")
            .dependsOn("bubbles.enabled")));
        list.add(new Entry(new Builder("look.bubble_in_text", CAT_LOOK, "look_colors", "MokaSecLookColors", "MokaLookInTextColor")
            .desc("MokaLookInTextColorDesc")
            .alt("✏️", 0xffff375f)
            .colorVal("")
            .dependsOn("bubbles.enabled")));
        list.add(new Entry(new Builder("look.noel", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaNoel")
            .desc("MokaNoelDesc")
            .boolVal(true)));
        list.add(new Entry(new Builder("look.avatar_shape_users", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaLookAvatarShape")
            .desc("MokaLookAvatarShapeDesc")
            .alt("👤", 0xffff375f)
            .choiceVal(0, AvatarShapes.CHOICE_RES)));
        list.add(new Entry(new Builder("look.avatar_shape_bots", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaLookAvatarShapeBots")
            .desc("MokaLookAvatarShapeBotsDesc")
            .alt("🤖", 0xffff375f)
            .choiceVal(0, AvatarShapes.CHOICE_RES)));
        list.add(new Entry(new Builder("look.avatar_shape_groups", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaLookAvatarShapeGroups")
            .desc("MokaLookAvatarShapeGroupsDesc")
            .alt("👥", 0xffff375f)
            .choiceVal(0, AvatarShapes.CHOICE_RES)));
        list.add(new Entry(new Builder("look.avatar_shape_channels", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaLookAvatarShapeChannels")
            .desc("MokaLookAvatarShapeChannelsDesc")
            .alt("📢", 0xffff375f)
            .choiceVal(0, AvatarShapes.CHOICE_RES)));
        list.add(new Entry(new Builder("look.avatar_shape_forums", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaLookAvatarShapeForums")
            .desc("MokaLookAvatarShapeForumsDesc")
            .alt("🗂", 0xffff375f)
            .choiceVal(0, AvatarShapes.CHOICE_RES)));
        list.add(new Entry(new Builder("look.app_icon", CAT_LOOK, "look_avatars", "MokaSecLookAvatars", "MokaAppIcon")
            .desc("MokaAppIconDesc")
            .alt("📱", 0xffff375f)
            .choiceVal(0, "MokaIconDefault", "MokaIconVintage", "MokaIconAqua", "MokaIconPremium", "MokaIconTurbo", "MokaIconNox")));
        list.add(new Entry(new Builder("fx.startup.enabled", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxStartupEnabled")
            .desc("MokaFxStartupEnabledDesc")
            .alt("✨", 0xffff375f)
            .boolVal(true)));
        list.add(new Entry(new Builder("fx.delete.enabled", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteEnabled")
            .desc("MokaFxDeleteEnabledDesc")
            .alt("💥", 0xffff375f)
            .boolVal(true)));
        list.add(new Entry(new Builder("fx.delete.style", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteStyle")
            .desc("MokaFxDeleteStyleDesc")
            .alt("🎇", 0xffff375f)
            .choiceVal(0, "MokaFxStyleShards", "MokaFxStyleDynamite", "MokaFxStylePortal", "MokaFxStyleDust")
            .dependsOn("fx.delete.enabled")));
        list.add(new Entry(new Builder("fx.delete.duration", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteDuration")
            .desc("MokaFxDeleteDurationDesc")
            .alt("⏱", 0xffff375f)
            .intVal(450, 300, 2500)
            .dependsOn("fx.delete.enabled")));
        list.add(new Entry(new Builder("fx.delete.size", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteSize")
            .desc("MokaFxDeleteSizeDesc")
            .alt("🧱", 0xffff375f)
            .intVal(16, 6, 40)
            .dependsOn("fx.delete.enabled")));
        list.add(new Entry(new Builder("fx.delete.speed", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteSpeed")
            .desc("MokaFxDeleteSpeedDesc")
            .alt("💨", 0xffff375f)
            .intVal(100, 30, 300)
            .dependsOn("fx.delete.enabled")));
        list.add(new Entry(new Builder("fx.delete.max_particles", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteMaxParticles")
            .desc("MokaFxDeleteMaxParticlesDesc")
            .alt("✨", 0xffff375f)
            .intVal(48, 30, 500)
            .dependsOn("fx.delete.enabled")));
        list.add(new Entry(new Builder("fx.delete.only_own", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteOnlyOwn")
            .desc("MokaFxDeleteOnlyOwnDesc")
            .alt("👤", 0xffff375f)
            .boolVal(false)
            .dependsOn("fx.delete.enabled")));
        list.add(new Entry(new Builder("fx.delete.color", CAT_LOOK, "look_effects", "MokaSecEffects", "MokaFxDeleteColor")
            .desc("MokaFxDeleteColorDesc")
            .alt("🎨", 0xffff375f)
            .colorVal("")
            .dependsOn("fx.delete.enabled")));

        // --- CHATS: Preset-compatible keys for Stage 2-3 ---
        list.add(new Entry(new Builder("chats.clawd", CAT_CHATS, "chats_pet", "MokaPetTitle", "MokaPetTitle")
            .desc("MokaPetDesc").boolVal(false)));
        list.add(new Entry(new Builder("chats.font", CAT_CHATS, "chats_font", "MokaSecFont", "MokaChatsFont")
            .desc("MokaChatsFontDesc")
            .alt("🔤", 0xff0a84ff)
            .choiceVal(0, FancyFontTransform.CHOICE_RES)));
        list.add(new Entry(new Builder("chats.bypass_protection", CAT_CHATS, "chats_protect", "MokaSecBypassProtect", "MokaBypassProtection")
            .desc("MokaBypassProtectionDesc")
            .alt("🔓", 0xff0a84ff)
            .boolVal(false)));
        list.add(new Entry(new Builder("filters.hide_blocked", CAT_CHATS, "blocked", "MokaSecBlocked", "MokaHideBlocked")
            .desc("MokaHideBlockedDesc")
            .alt("🚫", 0xff0a84ff)
            .boolVal(false)));
        list.add(new Entry(new Builder("adblock.hideSponsored", CAT_CHATS, "adblock", "MokaSecAdblock", "MokaHideSponsored")
            .desc("MokaHideSponsoredDesc")
            .alt("⛔️", 0xff0a84ff)
            .boolVal(true)));
        list.add(new Entry(new Builder("chats.reveal_spoilers", CAT_CHATS, "chats_messages", "MokaSecChatMessages", "MokaRevealSpoilers")
            .desc("MokaRevealSpoilersDesc")
            .alt("👁", 0xff0a84ff)
            .boolVal(false)));
        list.add(new Entry(new Builder("chats.short_edited", CAT_CHATS, "chats_messages", "MokaSecChatMessages", "MokaShortEdited")
            .desc("MokaShortEditedDesc")
            .alt("✏️", 0xff0a84ff)
            .boolVal(false)));
        list.add(new Entry(new Builder("chats.selection_limit", CAT_CHATS, "chats_messages", "MokaSecChatMessages", "MokaSelectionLimit")
            .desc("MokaSelectionLimitDesc")
            .alt("☑️", 0xff0a84ff)
            .intVal(500, 100, 3000)));
        list.add(new Entry(new Builder("bots.copyButtonData", CAT_CHATS, "chats_messages", "MokaSecChatMessages", "MokaCopyBotButton")
            .desc("MokaCopyBotButtonDesc")
            .alt("🤖", 0xff0a84ff)
            .boolVal(true)));
        list.add(new Entry(new Builder("time.showSeconds", CAT_CHATS, "chats_time", "MokaSecChatTime", "MokaShowSeconds")
            .desc("MokaShowSecondsDesc")
            .example("14:30 -> 14:30:45")
            .alt("⏳", 0xff0a84ff)
            .boolVal(false)));
        list.add(new Entry(new Builder("translation.provider", CAT_CHATS, "chats_translate", "MokaSecTranslate", "MokaTranslationProvider")
            .desc("MokaTranslationProviderDesc")
            .alt("🌐", 0xff0a84ff)
            .choiceVal(0, "MokaTranslateTelegram", "MokaTranslateGoogle")));
        list.add(new Entry(new Builder("chats.local_pins", CAT_LOOK, "look_chat_list", "MokaSecLookChatList", "MokaLocalPin")
            .stringVal("").hidden()));

        // --- HISTORY: Deleted & Edit History + Filters (Stage 3.4) ---
        list.add(new Entry(new Builder("history.save_deleted", CAT_HISTORY, "history_main", "MokaSecHistory", "MokaHistorySaveDeleted")
            .desc("MokaHistorySaveDeletedDesc")
            .alt("🗑", 0xffff453a)
            .boolVal(false)));
        list.add(new Entry(new Builder("history.show_ghosts", CAT_HISTORY, "history_main", "MokaSecHistory", "MokaHistoryShowGhosts")
            .desc("MokaHistoryShowGhostsDesc")
            .alt("👻", 0xffff453a)
            .boolVal(true)
            .dependsOn("history.save_deleted")));
        list.add(new Entry(new Builder("history.dim_deleted", CAT_HISTORY, "history_main", "MokaSecHistory", "MokaHistoryDimDeleted")
            .desc("MokaHistoryDimDeletedDesc")
            .alt("🌫", 0xffff453a)
            .boolVal(true)
            .dependsOn("history.show_ghosts")));
        list.add(new Entry(new Builder("history.save_edited", CAT_HISTORY, "history_main", "MokaSecHistory", "MokaHistorySaveEdited")
            .desc("MokaHistorySaveEditedDesc")
            .alt("✏️", 0xffff453a)
            .boolVal(false)));
        list.add(new Entry(new Builder("history.save_for_bots", CAT_HISTORY, "history_main", "MokaSecHistory", "MokaHistorySaveBots")
            .desc("MokaHistorySaveBotsDesc")
            .alt("🤖", 0xffff453a)
            .boolVal(false)));
        list.add(new Entry(new Builder("history.browser", CAT_HISTORY, "history_main", "MokaSecHistory", "MokaHistoryBrowserTitle")
            .desc("MokaHistoryBrowserDesc")
            .alt("📖", 0xffff453a)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("history.keep_days", CAT_HISTORY, "history_limits", "MokaSecHistoryLimits", "MokaHistoryKeepDays")
            .desc("MokaHistoryKeepDaysDesc")
            .alt("🗓", 0xffff453a)
            .intVal(30, 1, 365)));
        list.add(new Entry(new Builder("history.filters_enabled", CAT_HISTORY, "history_filters", "MokaSecFilters", "MokaRegexFiltersEnabled")
            .desc("MokaRegexFiltersEnabledDesc")
            .alt("🧹", 0xffff453a)
            .boolVal(false)));
        list.add(new Entry(new Builder("history.filters_ui", CAT_HISTORY, "history_filters", "MokaSecFilters", "MokaRegexFiltersTitle")
            .desc("MokaRegexFiltersDesc")
            .alt("⚙️", 0xffff453a)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("history.regex_rules", CAT_HISTORY, "history_filters", "MokaSecFilters", "MokaRegexFiltersTitle")
            .stringVal("").hidden()));

        // --- SECURITY (Stage 3.4) ---
        list.add(new Entry(new Builder("scam.guard", CAT_SECURITY, "security_scam", "MokaSecSecurity", "MokaScamGuard")
            .desc("MokaScamGuardDesc")
            .alt("🛡", 0xff30d158)
            .boolVal(true)));
        list.add(new Entry(new Builder("guard.contacts_only", CAT_SECURITY, "security_scam", "MokaSecSecurity", "MokaContactsOnlyPm")
            .desc("MokaContactsOnlyPmDesc")
            .alt("🔐", 0xff30d158)
            .boolVal(false)));
        list.add(new Entry(new Builder("guard.only_strangers", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardOnlyStrangers")
            .desc("MokaGuardOnlyStrangersDesc")
            .alt("👤", 0xff30d158)
            .boolVal(true)));
        list.add(new Entry(new Builder("guard.stickers", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardStickers")
            .desc("MokaGuardStickersDesc")
            .alt("🚫", 0xff30d158)
            .boolVal(false)));
        list.add(new Entry(new Builder("guard.sticker_count", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardStickerCount")
            .desc("MokaGuardStickerCountDesc")
            .alt("🔢", 0xff30d158)
            .intVal(5, 2, 50)
            .dependsOn("guard.stickers")));
        list.add(new Entry(new Builder("guard.sticker_seconds", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardStickerSeconds")
            .desc("MokaGuardStickerSecondsDesc")
            .alt("⏱", 0xff30d158)
            .intVal(10, 1, 120)
            .dependsOn("guard.stickers")));
        list.add(new Entry(new Builder("guard.threats", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardThreats")
            .desc("MokaGuardThreatsDesc")
            .alt("⚠️", 0xff30d158)
            .boolVal(false)));
        list.add(new Entry(new Builder("guard.threat_words", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardThreatWords")
            .desc("MokaGuardThreatWordsDesc")
            .alt("📝", 0xff30d158)
            .stringVal("dox, swat, сват, докс")
            .dependsOn("guard.threats")));
        list.add(new Entry(new Builder("guard.threat_exempt", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardThreatExempt")
            .desc("MokaGuardThreatExemptDesc")
            .alt("✅", 0xff30d158)
            .stringVal("")
            .dependsOn("guard.threats")));
        list.add(new Entry(new Builder("guard.mass_add", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardMassAdd")
            .desc("MokaGuardMassAddDesc")
            .alt("🛡", 0xff30d158)
            .boolVal(false)));
        list.add(new Entry(new Builder("guard.mass_count", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardMassCount")
            .desc("MokaGuardMassCountDesc")
            .alt("🔢", 0xff30d158)
            .intVal(3, 2, 20)
            .dependsOn("guard.mass_add")));
        list.add(new Entry(new Builder("guard.mass_minutes", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardMassMinutes")
            .desc("MokaGuardMassMinutesDesc")
            .alt("⏱", 0xff30d158)
            .intVal(10, 1, 180)
            .dependsOn("guard.mass_add")));
        list.add(new Entry(new Builder("guard.mass_leave", CAT_SECURITY, "security_guards", "MokaSecGuards", "MokaGuardMassLeave")
            .desc("MokaGuardMassLeaveDesc")
            .alt("🚪", 0xff30d158)
            .boolVal(false)
            .dependsOn("guard.mass_add")));
        list.add(new Entry(new Builder("passcode.fake_manage", CAT_SECURITY, "security_passcode", "MokaSecPasscode", "MokaFakePasscodeTitle")
            .desc("MokaFakePasscodeDesc")
            .alt("🔑", 0xff30d158)
            .actionVal("MokaOpen")));

        // --- MUSIC (Stage 5) ---
        list.add(new Entry(new Builder("player.open_hub", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaOpenMusicHub")
            .desc("MokaOpenMusicHubDesc")
            .alt("🎧", 0xffbf5af2)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("player.island", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicIsland")
            .desc("MokaMusicIslandDesc")
            .boolVal(true)));
        list.add(new Entry(new Builder("player.vinyl", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicVinyl")
            .desc("MokaMusicVinylDesc")
            .alt("💿", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("player.expressive_seek", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicExpressiveSeek")
            .desc("MokaMusicExpressiveSeekDesc")
            .alt("📈", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("player.dynamic_background", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicDynamicBg")
            .desc("MokaMusicDynamicBgDesc")
            .alt("🔵", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("player.cover_colors", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicCoverColors")
            .desc("MokaMusicCoverColorsDesc")
            .alt("🎨", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("player.motion_covers", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicMotionCovers")
            .desc("MokaMusicMotionCoversDesc")
            .alt("🎞", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("lyrics.enabled", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicLyrics")
            .desc("MokaMusicLyricsDesc")
            .alt("🎵", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("player.autoplay_next", CAT_MUSIC, "music_player", "MokaSecMusic", "MokaMusicAutoplay")
            .desc("MokaMusicAutoplayDesc")
            .alt("⏭", 0xffbf5af2)
            .boolVal(true)));
        list.add(new Entry(new Builder("player.audio_filter", CAT_MUSIC, "music_audio", "MokaSecMusicAudio", "MokaAudioFilter")
            .desc("MokaAudioFilterDesc")
            .alt("🎙", 0xffbf5af2)
            .choiceVal(0, "MokaAudioFilterNone", "MokaAudioFilterBass", "MokaAudioFilterHall", "MokaAudioFilterRoom", "MokaAudioFilterEcho", "MokaAudioFilterUnderwater", "MokaAudioFilterPhone")));
        list.add(new Entry(new Builder("player.eq_ui", CAT_MUSIC, "music_audio", "MokaSecMusicAudio", "MokaMusicEqTitle")
            .desc("MokaMusicEqDesc")
            .alt("🎚", 0xffbf5af2)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("player.bass_boost", CAT_MUSIC, "music_audio", "MokaSecMusicAudio", "MokaMusicBassBoost")
            .intVal(0, 0, 1000).hidden()));
        list.add(new Entry(new Builder("player.eq_bands", CAT_MUSIC, "music_audio", "MokaSecMusicAudio", "MokaMusicEqTitle")
            .stringVal("").hidden()));
        list.add(new Entry(new Builder("soundcloud.account", CAT_MUSIC, "music_soundcloud", "MokaSecSoundCloud", "MokaSoundCloudLogin")
            .desc("MokaSoundCloudLoginDesc")
            .alt("☁️", 0xffff9f0a)
            .actionVal("MokaOpen")));

        // --- TOOLS (Stage 3) ---
        list.add(new Entry(new Builder("inline.enabled", CAT_TOOLS, "tools_inline", "MokaSecTools", "MokaToolsInline")
            .desc("MokaToolsInlineDesc")
            .example("2+2 -> 4")
            .alt("🔧", 0xff64d2ff)
            .boolVal(true)));
        list.add(new Entry(new Builder("inline.math", CAT_TOOLS, "tools_inline", "MokaSecTools", "MokaInlineMath")
            .desc("MokaInlineMathDesc")
            .alt("➗", 0xff64d2ff)
            .boolVal(true)
            .dependsOn("inline.enabled")));
        list.add(new Entry(new Builder("inline.degrees", CAT_TOOLS, "tools_inline", "MokaSecTools", "MokaInlineDegrees")
            .desc("MokaInlineDegreesDesc")
            .alt("📐", 0xff64d2ff)
            .boolVal(false)
            .dependsOn("inline.enabled")));
        list.add(new Entry(new Builder("inline.units", CAT_TOOLS, "tools_inline", "MokaSecTools", "MokaInlineUnits")
            .desc("MokaInlineUnitsDesc")
            .alt("📏", 0xff64d2ff)
            .boolVal(true)
            .dependsOn("inline.enabled")));
        list.add(new Entry(new Builder("inline.currency", CAT_TOOLS, "tools_inline", "MokaSecTools", "MokaInlineCurrency")
            .desc("MokaInlineCurrencyDesc")
            .alt("💱", 0xff64d2ff)
            .boolVal(true)
            .dependsOn("inline.enabled")));
        list.add(new Entry(new Builder("inline.timezones", CAT_TOOLS, "tools_inline", "MokaSecTools", "MokaInlineTimezones")
            .desc("MokaInlineTimezonesDesc")
            .alt("🕒", 0xff64d2ff)
            .boolVal(true)
            .dependsOn("inline.enabled")));
        list.add(new Entry(new Builder("snippets.enabled", CAT_TOOLS, "tools_snippets", "MokaSecSnippets", "MokaSnippetsEnabled")
            .desc("MokaSnippetsEnabledDesc")
            .alt("⚡", 0xff64d2ff)
            .boolVal(true)));
        list.add(new Entry(new Builder("snippets.manage", CAT_TOOLS, "tools_snippets", "MokaSecSnippets", "MokaSnippetsTitle")
            .desc("MokaSnippetsManageDesc")
            .alt("📝", 0xff64d2ff)
            .actionVal("")));
        list.add(new Entry(new Builder("quote.theme", CAT_TOOLS, "tools_quote", "MokaSecQuote", "MokaQuoteTheme")
            .desc("MokaQuoteThemeDesc")
            .alt("🌗", 0xff64d2ff)
            .choiceVal(0, "MokaQuoteDark", "MokaQuoteLight")));
        list.add(new Entry(new Builder("quote.names", CAT_TOOLS, "tools_quote", "MokaSecQuote", "MokaQuoteNames")
            .desc("MokaQuoteNamesDesc")
            .alt("🫥", 0xff64d2ff)
            .choiceVal(0, "MokaMaskNone", "MokaMaskBlur", "MokaMaskPixel", "MokaMaskFill")));
        list.add(new Entry(new Builder("quote.avatars", CAT_TOOLS, "tools_quote", "MokaSecQuote", "MokaQuoteAvatars")
            .desc("MokaQuoteAvatarsDesc")
            .alt("👤", 0xff64d2ff)
            .choiceVal(0, "MokaMaskNone", "MokaMaskBlur", "MokaMaskPixel", "MokaMaskFill")));
        list.add(new Entry(new Builder("quote.gradient", CAT_TOOLS, "tools_quote", "MokaSecQuote", "MokaQuoteGradient")
            .desc("MokaQuoteGradientDesc")
            .alt("🌈", 0xff64d2ff)
            .choiceVal(6, "MokaQuoteBgSolid", "MokaQuoteGradSunset", "MokaQuoteGradOcean", "MokaQuoteGradNight", "MokaQuoteGradViolet", "MokaQuoteGradMint", "MokaQuoteGradGraphite", "MokaQuoteGradLight")));
        list.add(new Entry(new Builder("quote.time", CAT_TOOLS, "tools_quote", "MokaSecQuote", "MokaQuoteTime")
            .desc("MokaQuoteTimeDesc")
            .alt("🕒", 0xff64d2ff)
            .boolVal(true)));
        list.add(new Entry(new Builder("quote.watermark", CAT_TOOLS, "tools_quote", "MokaSecQuote", "MokaQuoteWatermark")
            .desc("MokaQuoteWatermarkDesc")
            .alt("💎", 0xff64d2ff)
            .boolVal(true)));

        list.add(new Entry(new Builder("saveinator.enabled", CAT_TOOLS, "tools_saveinator", "MokaSecSaveinator", "MokaSaveinatorEnabled")
            .desc("MokaSaveinatorEnabledDesc")
            .alt("📥", 0xff64d2ff)
            .boolVal(true)));
        list.add(new Entry(new Builder("saveinator.media", CAT_TOOLS, "tools_saveinator", "MokaSecSaveinator", "MokaSaveFormat")
            .desc("MokaSaveFormatDesc")
            .alt("🎞", 0xff64d2ff)
            .choiceVal(0, "MokaSaveMediaAuto", "MokaSaveMediaVideo", "MokaSaveMediaAudio", "MokaSaveMediaPhotos", "MokaSaveMediaArticle")
            .dependsOn("saveinator.enabled")));
        list.add(new Entry(new Builder("saveinator.quality", CAT_TOOLS, "tools_saveinator", "MokaSecSaveinator", "MokaSaveQuality")
            .desc("MokaSaveQualityDesc")
            .alt("📶", 0xff64d2ff)
            .choiceVal(0, "MokaSaveQualBest", "MokaSaveQual1080", "MokaSaveQual720", "MokaSaveQual480", "MokaSaveQual360")
            .dependsOn("saveinator.enabled")));

        list.add(new Entry(new Builder("feed.open", CAT_TOOLS, "tools_actions", "MokaSecToolsActions", "MokaFeedTitle")
            .desc("MokaFeedDesc")
            .alt("📰", 0xff64d2ff)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("misc.ping_dc", CAT_TOOLS, "tools_actions", "MokaSecToolsActions", "MokaPingTitle")
            .desc("MokaPingDesc")
            .alt("📡", 0xff64d2ff)
            .actionVal("MokaOpen")));
        list.add(new Entry(new Builder("misc.stars_stats", CAT_TOOLS, "tools_actions", "MokaSecToolsActions", "MokaStarsTitle")
            .desc("MokaStarsDesc")
            .alt("⭐️", 0xff64d2ff)
            .actionVal("MokaOpen")));

        // --- COMMANDS ---
        list.add(new Entry(new Builder("commands.enabled", CAT_COMMANDS, "commands_main", "MokaSecCommands", "MokaCommandsEnabled")
            .desc("MokaCommandsEnabledDesc")
            .alt("⌨️", 0xff5e5ce6)
            .boolVal(true)));
        list.add(new Entry(new Builder("commands.aliases_ui", CAT_COMMANDS, "commands_main", "MokaSecCommands", "MokaAliasesTitle")
            .desc("MokaAliasesDesc")
            .alt("🔀", 0xff5e5ce6)
            .actionVal("")));
        list.add(new Entry(new Builder("commands.aliases", CAT_COMMANDS, "commands_main", "MokaSecCommands", "MokaAliasesTitle")
            .stringVal("").hidden()));

        // --- SYSTEM: Badges / Lag / Preset Data (.mokaset export/import/reset active now!) ---
        list.add(new Entry(new Builder("badges.enabled", CAT_SYSTEM, "system_badges", "MokaSecBadges", "MokaBadgesShow")
            .desc("MokaBadgesShowDesc")
            .alt("⭐️", 0xff8e8e93)
            .boolVal(true)));
        list.add(new Entry(new Builder("lag.fps_counter", CAT_SYSTEM, "system_perf", "MokaSecPerf", "MokaShowFps")
            .desc("MokaShowFpsDesc")
            .alt("📈", 0xff8e8e93)
            .boolVal(false)));
        list.add(new Entry(new Builder("misc.autoclean_days", CAT_SYSTEM, "system_perf", "MokaSecPerf", "MokaAutocleanDays")
            .desc("MokaAutocleanDaysDesc")
            .alt("🧹", 0xff8e8e93)
            .intVal(0, 0, 365)));
        list.add(new Entry(new Builder("update.check", CAT_SYSTEM, "system_perf", "MokaSecPerf", "MokaUpdateCheck")
            .desc("MokaUpdateCheckDesc")
            .alt("🔄", 0xff8e8e93)
            .actionVal("")));

        list.add(new Entry(new Builder("system.export_mokaset", CAT_SYSTEM, "system_data", "MokaSecData", "MokaDataExport")
            .desc("MokaDataExportDesc")
            .note("MokaDataSectionNote")
            .alt("📤", 0xff8e8e93)
            .actionVal("")));
        list.add(new Entry(new Builder("system.import_mokaset", CAT_SYSTEM, "system_data", "MokaSecData", "MokaDataImport")
            .desc("MokaDataImportDesc")
            .alt("📥", 0xff8e8e93)
            .actionVal("")));
        list.add(new Entry(new Builder("system.reset_all", CAT_SYSTEM, "system_data", "MokaSecData", "MokaDataResetAll")
            .desc("MokaDataResetAllDesc")
            .alt("↩️", 0xffff453a)
            .actionVal("")));

        ENTRIES = Collections.unmodifiableList(list);
        Map<String, Entry> map = new LinkedHashMap<>();
        for (Entry e : list) {
            map.put(e.key, e);
        }
        BY_KEY = Collections.unmodifiableMap(map);
    }

    public static List<CategoryMeta> categories() {
        return CATEGORIES;
    }

    public static CategoryMeta findCategory(String id) {
        for (CategoryMeta c : CATEGORIES) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return null;
    }

    public static List<Entry> entries() {
        return ENTRIES;
    }

    public static List<Entry> entriesForCategory(String categoryId) {
        List<Entry> result = new ArrayList<>();
        for (Entry e : ENTRIES) {
            if (e.category.equals(categoryId)) {
                result.add(e);
            }
        }
        return result;
    }

    public static Entry find(String key) {
        return BY_KEY.get(key);
    }
}

