// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.mokagram.MokagramPresetCodec;
import org.telegram.messenger.mokagram.MokagramSettings;
import org.telegram.messenger.mokagram.MokagramSettingsRegistry;
import org.telegram.messenger.mokagram.PrivacyLockController;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Category settings page rendered dynamically from MokagramSettingsRegistry.
 */
public final class MokagramCategoryActivity extends UniversalFragment implements MokagramSettings.Listener {
    private static final int REQ_EXPORT_MOKASET = 9101;
    private static final int REQ_IMPORT_MOKASET = 9102;

    private final String categoryId;
    private String searchQuery = "";
    private final Map<String, Integer> sectionPositions = new LinkedHashMap<>();
    private final Runnable refreshRows = () -> {
        if (listView != null && listView.adapter != null) listView.adapter.update(false);
    };

    private void requestRefresh() {
        AndroidUtilities.cancelRunOnUIThread(refreshRows);
        AndroidUtilities.runOnUIThread(refreshRows, 16);
    }

    public MokagramCategoryActivity(String categoryId) {
        this(categoryId, "");
    }

    public MokagramCategoryActivity(String categoryId, String initialQuery) {
        this.categoryId = categoryId != null ? categoryId : MokagramSettingsRegistry.CAT_LOOK;
        this.searchQuery = initialQuery != null ? initialQuery : "";
    }

    @Override
    public boolean onFragmentCreate() {
        MokagramSettings.addListener(this);
        if (MokagramSettingsRegistry.CAT_LOOK.equals(categoryId)) NoelFrame.refresh(this::requestRefresh);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        MokagramSettings.removeListener(this);
        AndroidUtilities.cancelRunOnUIThread(refreshRows);
        super.onFragmentDestroy();
    }

    @Override
    public void onSettingChanged(String key) {
        requestRefresh();
    }

    @Override
    public View createView(Context context) {
        View root = super.createView(context);
        listView.setSections(dp(MokaUi.OUTER_SIDE_DP), dp(MokaUi.CARD_RADIUS_DP), false);
        listView.setItemAnimator(null);
        actionBar.setCastShadows(false);

        ActionBarMenu menu = actionBar.createMenu();
        ActionBarMenuItem searchItem = menu.addItem(0, R.drawable.outline_header_search, resourceProvider)
            .setIsSearchField(true)
            .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                @Override
                public void onSearchCollapse() {
                    searchQuery = "";
                    requestRefresh();
                }

                @Override
                public void onTextChanged(EditText editText) {
                    searchQuery = editText.getText().toString();
                    AndroidUtilities.cancelRunOnUIThread(refreshRows);
                    AndroidUtilities.runOnUIThread(refreshRows, searchQuery.isEmpty() ? 0 : 110);
                }
            });
        searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search));
        if (!TextUtils.isEmpty(searchQuery)) {
            // Opening the field dispatches an empty text change before the initial query.
            String initial = searchQuery;
            searchItem.openSearch(false);
            searchItem.setSearchFieldText(initial, false);
        }
        return root;
    }

    @Override
    protected CharSequence getTitle() {
        MokagramSettingsRegistry.CategoryMeta meta = MokagramSettingsRegistry.findCategory(categoryId);
        return meta != null ? MokaUi.str(getContext(), meta.titleRes) : MokaUi.str(getContext(), "MokagramHubTitle");
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        Context ctx = getContext();
        sectionPositions.clear();

        if (MokagramSettingsRegistry.CAT_TOOLS.equals(categoryId) && TextUtils.isEmpty(searchQuery)) {
            items.add(UItem.asButton(-9105, R.drawable.outline_attach_camera_24, MokaUi.str(ctx, "MokaShotPreview")));
        }

        if (MokagramSettingsRegistry.CAT_LOOK.equals(categoryId) && TextUtils.isEmpty(searchQuery)) {
            items.add(UItem.asCustomShadow(makeLookChipsBar(ctx)));
            items.add(UItem.asButton(-9103, R.drawable.msg_photoeditor, MokaUi.str(ctx, "MokaLocalCover")));
            long owner = getUserConfig().getClientUserId();
            items.add(UItem.asButton(-9106, R.drawable.msg_photos, MokaUi.str(ctx,
                    BannerSync.enabled(owner) ? "MokaCloudOn" : "MokaCloudOff")));
            if (MokaAppearance.local(owner).isFile())
                items.add(UItem.asButton(-9107,R.drawable.msg_mini_upload,MokaUi.str(ctx,"MokaPublishCover")));
            items.add(UItem.asButton(-9104, R.drawable.msg_payment_card, MokaUi.str(ctx, "MokaCardTheme")));
        }

        List<MokagramSettingsRegistry.Entry> rawEntries = MokagramSettingsRegistry.entriesForCategory(categoryId);
        Map<String, List<MokagramSettingsRegistry.Entry>> sections = new LinkedHashMap<>();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);

        for (MokagramSettingsRegistry.Entry entry : rawEntries) {
            if (entry.hidden) {
                continue;
            }
            if (!TextUtils.isEmpty(q)) {
                String t = MokaUi.str(ctx, entry.titleRes).toLowerCase(Locale.ROOT);
                String d = MokaUi.str(ctx, entry.descriptionRes).toLowerCase(Locale.ROOT);
                String k = entry.key.toLowerCase(Locale.ROOT);
                String section = MokaUi.str(ctx, entry.sectionTitleRes).toLowerCase(Locale.ROOT);
                if (!t.contains(q) && !d.contains(q) && !k.contains(q) && !section.contains(q)) {
                    continue;
                }
            }
            sections.computeIfAbsent(entry.sectionId, k -> new ArrayList<>()).add(entry);
        }

        if (sections.isEmpty()) {
            items.add(UItem.asShadow(MokaUi.str(ctx, "MokaSearchNoResults")));
            return;
        }

        for (Map.Entry<String, List<MokagramSettingsRegistry.Entry>> sec : sections.entrySet()) {
            List<MokagramSettingsRegistry.Entry> group = sec.getValue();
            MokagramSettingsRegistry.Entry headEntry = group.get(0);
            sectionPositions.put(sec.getKey(), items.size());

            MokaSectionHeaderCell header = new MokaSectionHeaderCell(ctx, resourceProvider);
            boolean canResetSection = MokagramSettings.isSectionChanged(categoryId, sec.getKey());
            header.bind(MokaUi.str(ctx, headEntry.sectionTitleRes), canResetSection, v -> {
                MokagramSettings.resetSection(categoryId, sec.getKey());
                requestRefresh();
            });
            items.add(UItem.asCustom(header));

            if ("look_avatars".equals(sec.getKey()) && TextUtils.isEmpty(q)) {
                items.add(UItem.asCheck(-9118, MokaUi.str(ctx, "MokaNoelPublic"))
                        .setChecked(NoelFrame.published(getUserConfig().getClientUserId())));
            }
            String note = "";
            for (MokagramSettingsRegistry.Entry entry : group) {
                if (!TextUtils.isEmpty(entry.sectionNoteRes)) {
                    note = MokaUi.str(ctx, entry.sectionNoteRes);
                }
                if (!TextUtils.isEmpty(entry.dependsOn) && !MokagramSettings.getBool(entry.dependsOn) && TextUtils.isEmpty(q)) {
                    continue;
                }
                MokaSettingRowCell cell = new MokaSettingRowCell(ctx, resourceProvider);
                String overrideVal = null;
                if ("ghost.schedule_label".equals(entry.key)) {
                    overrideVal = formatScheduleValue(ctx);
                } else if ("ghost.exceptions_ui".equals(entry.key)) {
                    int cnt = MokagramSettings.getReadExceptions().size();
                    overrideVal = cnt > 0 ? String.valueOf(cnt) : MokaUi.str(ctx, "MokaNone");
                } else if ("privacy.lock_all".equals(entry.key)) {
                    overrideVal = PrivacyLockController.isLocked(currentAccount)
                        ? MokaUi.str(ctx, "MokaActive")
                        : MokaUi.str(ctx, "MokaOpen");
                } else if ("snippets.manage".equals(entry.key)) {
                    int cnt = org.telegram.messenger.mokagram.SnippetsStore.names().size();
                    overrideVal = cnt > 0 ? String.valueOf(cnt) : MokaUi.str(ctx, "MokaNone");
                } else if ("commands.aliases_ui".equals(entry.key)) {
                    int cnt = org.telegram.messenger.mokagram.QuickCommandsParser.parseAliases(MokagramSettings.getString("commands.aliases")).size();
                    overrideVal = cnt > 0 ? String.valueOf(cnt) : MokaUi.str(ctx, "MokaNone");
                }
                cell.bind(entry, searchQuery, overrideVal, () -> {
                    org.telegram.messenger.mokagram.MokagramAppearance.onSettingChanged(entry.key);
                    if (entry.requiresRestart) {
                        MokaUi.scheduleRestartPrompt(this);
                    }
                    requestRefresh();
                }, v -> handleEntryClick(entry));
                items.add(UItem.asCustom(cell));
            }
            items.add(UItem.asShadow(TextUtils.isEmpty(note) ? null : note));
        }
    }

    private View makeLookChipsBar(Context ctx) {
        HorizontalScrollView scroll = new HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(MokaUi.OUTER_SIDE_DP), dp(6), dp(MokaUi.OUTER_SIDE_DP), dp(6));

        addChip(ctx, row, MokaUi.str(ctx, "MokaChipBubbles"), "look_chat");
        addChip(ctx, row, MokaUi.str(ctx, "MokaChipColors"), "look_colors");
        addChip(ctx, row, MokaUi.str(ctx, "MokaChipAvatars"), "look_avatars");
        addChip(ctx, row, MokaUi.str(ctx, "MokaChipEffects"), "look_effects");

        scroll.addView(row);
        return scroll;
    }

    private void addChip(Context ctx, LinearLayout row, String label, String targetSection) {
        TextView chip = new TextView(ctx);
        chip.setText(label);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        chip.setTypeface(AndroidUtilities.bold());
        int black = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider);
        int bg = Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourceProvider), 0.16f);
        chip.setTextColor(black);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(14), dp(6), dp(14), dp(6));
        chip.setMinimumHeight(dp(32));
        chip.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), bg, Theme.multAlpha(black, 0.15f)));
        MokaUi.pressFeedback(chip);
        chip.setOnClickListener(v -> {
            Integer pos = sectionPositions.get(targetSection);
            if (pos != null && listView != null) {
                if (listView.getLayoutManager() == null) return;
                androidx.recyclerview.widget.LinearSmoothScroller scroller =
                        new androidx.recyclerview.widget.LinearSmoothScroller(ctx) {
                    @Override protected int getVerticalSnapPreference() { return SNAP_TO_START; }
                };
                scroller.setTargetPosition(pos);
                listView.getLayoutManager().startSmoothScroll(scroller);
            }
        });
        row.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 32, 0, 0, 8, 0));
    }

    private String formatScheduleValue(Context ctx) {
        if (!MokagramSettings.getBool("ghost.schedule")) {
            return MokaUi.str(ctx, "MokaOff");
        }
        return MokagramSettings.getString("ghost.schedule_from") + " - " + MokagramSettings.getString("ghost.schedule_to");
    }

    private void handleEntryClick(MokagramSettingsRegistry.Entry entry) {
        if (!entry.availableOnAndroid) {
            return;
        }
        switch (entry.kind) {
            case BOOL:
                MokagramSettings.setBool(entry.key, !MokagramSettings.getBool(entry.key));
                org.telegram.messenger.mokagram.MokagramAppearance.onSettingChanged(entry.key);
                if (entry.requiresRestart) {
                    MokaUi.scheduleRestartPrompt(this);
                }
                requestRefresh();
                break;
            case CHOICE:
                showChoiceDialog(entry);
                break;
            case COLOR:
                MokaUi.showColorPickerDialog(
                    getParentActivity(),
                    resourceProvider,
                    MokaUi.str(getContext(), entry.titleRes),
                    MokagramSettings.getString(entry.key),
                    color -> {
                        MokagramSettings.setString(entry.key, color);
                        org.telegram.messenger.mokagram.MokagramAppearance.onSettingChanged(entry.key);
                        if (entry.requiresRestart) {
                            MokaUi.scheduleRestartPrompt(this);
                        }
                        requestRefresh();
                    }
                );
                break;
            case STRING:
                showStringDialog(entry);
                break;
            case ACTION:
                handleAction(entry.key);
                break;
            case INT:
                break;
        }
    }

    private void handleAction(String key) {
        if ("ghost.schedule_label".equals(key)) {
            showGhostScheduleDialog();
        } else if ("ghost.exceptions_ui".equals(key)) {
            MokaGhostExceptionsDialog.show(this, this::requestRefresh);
        } else if ("privacy.lock_all".equals(key)) {
            MokaPrivacyLockDialog.show(this, this::requestRefresh);
        } else if ("snippets.manage".equals(key)) {
            presentFragment(new SnippetsManagerActivity());
        } else if ("commands.aliases_ui".equals(key)) {
            presentFragment(new CommandAliasesActivity());
        } else if ("feed.open".equals(key)) {
            presentFragment(new MokagramFeedActivity());
        } else if ("misc.ping_dc".equals(key)) {
            DcPingDialog.show(this);
        } else if ("misc.stars_stats".equals(key)) {
            StarsStatsSheet.show(this);
        } else if ("history.browser".equals(key)) {
            presentFragment(new MokagramHistoryActivity());
        } else if ("history.filters_ui".equals(key)) {
            presentFragment(new RegexFiltersActivity());
        } else if ("passcode.fake_manage".equals(key)) {
            presentFragment(new FakePasscodeActivity());
        } else if ("player.open_hub".equals(key)) {
            MokagramPlayerActivity.open(this);
        } else if ("player.eq_ui".equals(key)) {
            AudioFilterController.showEqualizerDialog(getParentActivity(), resourceProvider, this::requestRefresh);
        } else if ("soundcloud.account".equals(key)) {
            if (org.telegram.messenger.mokagram.SoundCloudClient.isSignedIn()) {
                Context ctx = getParentActivity();
                if (ctx != null) {
                    new AlertDialog.Builder(ctx, resourceProvider)
                        .setTitle(MokaUi.str(ctx, "MokaSoundCloudLogin"))
                        .setMessage(MokaUi.str(ctx, "MokaSoundCloudConnected") + ": " + org.telegram.messenger.mokagram.SoundCloudClient.getUsername())
                        .setNeutralButton(MokaUi.str(ctx, "MokaSoundCloudLogout"), (d, w) -> {
                            org.telegram.messenger.mokagram.SoundCloudClient.clearSession();
                            android.webkit.CookieManager.getInstance().removeAllCookies(null);
                            requestRefresh();
                        })
                        .setPositiveButton(LocaleController.getString(R.string.OK), null)
                        .show();
                }
            } else {
                presentFragment(new SoundCloudLoginActivity(this::requestRefresh));
            }
        } else if ("update.check".equals(key)) {
            org.telegram.messenger.mokagram.MokagramUpdater.check(this);
        } else if ("system.export_mokaset".equals(key)) {
            startExportMokaset();
        } else if ("system.import_mokaset".equals(key)) {
            startImportMokaset();
        } else if ("system.reset_all".equals(key)) {
            confirmResetAll();
        }
    }

    private CharSequence shapeLabel(Context context, String label, int shape, boolean selected) {
        final int size = dp(22);
        android.graphics.Bitmap mask = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        int color = selected ? MokaUi.accentColor(resourceProvider)
                : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourceProvider);
        paint.setColor(color);
        new android.graphics.Canvas(mask).drawPath(AvatarShapeRenderer.getPath(shape, 1, 1, size - 2, size - 2), paint);
        android.text.SpannableString text = new android.text.SpannableString("\uFFFC   " + label);
        text.setSpan(new android.text.style.ImageSpan(context, mask, android.text.style.DynamicDrawableSpan.ALIGN_BOTTOM),
                0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (selected) {
            text.setSpan(new android.text.style.ForegroundColorSpan(color), 1, text.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private void showChoiceDialog(MokagramSettingsRegistry.Entry entry) {
        Context ctx = getParentActivity();
        if (ctx == null || entry.choiceRes.length == 0) {
            return;
        }
        CharSequence[] labels = new CharSequence[entry.choiceRes.length];
        for (int i = 0; i < entry.choiceRes.length; i++) {
            String label = MokaUi.str(ctx, entry.choiceRes[i]);
            labels[i] = entry.key.startsWith("look.avatar_shape_")
                    ? shapeLabel(ctx, label, i, i == MokagramSettings.getInt(entry.key)) : label;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle(MokaUi.str(ctx, entry.titleRes));
        builder.setItems(labels, (d, which) -> {
            MokagramSettings.setInt(entry.key, which);
            org.telegram.messenger.mokagram.MokagramAppearance.onSettingChanged(entry.key);
            if ("player.audio_filter".equals(entry.key)) {
                AudioFilterController.onSettingChanged();
            }
            if ("look.app_icon".equals(entry.key)) {
                org.telegram.ui.LauncherIconController.LauncherIcon[] icons =
                    org.telegram.ui.LauncherIconController.LauncherIcon.values();
                if (which >= 0 && which < icons.length) {
                    org.telegram.ui.LauncherIconController.setIcon(icons[which]);
                }
            }
            if (entry.requiresRestart) {
                MokaUi.scheduleRestartPrompt(this);
            }
            requestRefresh();
        });
        builder.show();
    }

    private void showStringDialog(MokagramSettingsRegistry.Entry entry) {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        EditText input = new EditText(ctx);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(MokagramSettings.getString(entry.key));
        input.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
        input.setPadding(dp(16), dp(12), dp(16), dp(12));

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle(MokaUi.str(ctx, entry.titleRes));
        builder.setView(input);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Save), (d, w) -> {
            MokagramSettings.setString(entry.key, input.getText().toString());
            if (entry.requiresRestart) {
                MokaUi.scheduleRestartPrompt(this);
            }
            requestRefresh();
        });
        builder.show();
    }

    private void showGhostScheduleDialog() {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        String[] keys = {"ghost.schedule", "ghost.sched_read", "ghost.sched_online", "ghost.sched_typing", "ghost.sched_stories"};
        String[] labels = {
            MokaUi.str(ctx, "MokaGhostScheduleEnabled"),
            MokaUi.str(ctx, "MokaGhostDontRead"),
            MokaUi.str(ctx, "MokaGhostHideOnline"),
            MokaUi.str(ctx, "MokaGhostHideTyping"),
            MokaUi.str(ctx, "MokaGhostHideStories")
        };
        boolean[] checked = new boolean[keys.length];
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(8), dp(20), dp(4));

        for (int i = 0; i < keys.length; i++) {
            final int idx = i;
            checked[idx] = MokagramSettings.getBool(keys[idx]);

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));

            TextView tv = new TextView(ctx);
            tv.setText(labels[idx]);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
            row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 0, 0, 12, 0));

            org.telegram.ui.Components.Switch sw = new org.telegram.ui.Components.Switch(ctx, resourceProvider);
            sw.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            sw.setChecked(checked[idx], false);
            sw.setClickable(false);
            sw.setFocusable(false);
            row.addView(sw, LayoutHelper.createLinear(44, 28));

            row.setOnClickListener(v -> {
                checked[idx] = !checked[idx];
                sw.setChecked(checked[idx], true);
            });
            container.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle(MokaUi.str(ctx, "MokaGhostSchedule") + " (" + MokagramSettings.getString("ghost.schedule_from") + " - " + MokagramSettings.getString("ghost.schedule_to") + ")");
        builder.setView(container);
        builder.setNeutralButton(LocaleController.getString(R.string.MokagramScheduleTime), (d, w) -> {
            for (int i = 0; i < keys.length; i++) {
                MokagramSettings.setBool(keys[i], checked[i]);
            }
            pickScheduleTimes();
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Save), (d, w) -> {
            for (int i = 0; i < keys.length; i++) {
                MokagramSettings.setBool(keys[i], checked[i]);
            }
            requestRefresh();
        });
        builder.show();
    }

    private void pickScheduleTimes() {
        Activity act = getParentActivity();
        if (act == null) {
            return;
        }
        int from = MokagramSettings.minute("ghost.schedule_from", 23 * 60);
        new TimePickerDialog(act, (p1, h1, m1) -> {
            MokagramSettings.setMinute("ghost.schedule_from", h1 * 60 + m1);
            int to = MokagramSettings.minute("ghost.schedule_to", 7 * 60);
            new TimePickerDialog(act, (p2, h2, m2) -> {
                MokagramSettings.setMinute("ghost.schedule_to", h2 * 60 + m2);
                requestRefresh();
            }, to / 60, to % 60, true).show();
        }, from / 60, from % 60, true).show();
    }

    private void startExportMokaset() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "mokagram.mokaset");
            startActivityForResult(intent, REQ_EXPORT_MOKASET);
        } catch (Throwable e) {
            FileLog.e(e);
            BulletinFactory.of(this).createErrorBulletin(MokaUi.str(getContext(), "MokaExportFailed")).show();
        }
    }

    private void startImportMokaset() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_IMPORT_MOKASET);
        } catch (Throwable e) {
            FileLog.e(e);
            BulletinFactory.of(this).createErrorBulletin(MokaUi.str(getContext(), "MokaImportFailed")).show();
        }
    }

    private void confirmResetAll() {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle(MokaUi.str(ctx, "MokaResetAllConfirmTitle"));
        builder.setMessage(MokaUi.str(ctx, "MokaResetAllConfirmDesc"));
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(MokaUi.str(ctx, "MokaReset"), (d, w) -> {
            MokagramSettings.resetAll();
            requestRefresh();
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, MokaUi.str(ctx, "MokaResetAllDone")).show();
        });
        builder.show();
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null || getParentActivity() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == 9103) {
            saveCover(uri);
        } else if (requestCode == REQ_EXPORT_MOKASET) {
            try (OutputStream out = getParentActivity().getContentResolver().openOutputStream(uri)) {
                if (out != null) {
                    out.write(MokagramSettings.exportMokaset().getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, MokaUi.str(getContext(), "MokaExportDone")).show();
                }
            } catch (Throwable e) {
                FileLog.e(e);
                BulletinFactory.of(this).createErrorBulletin(MokaUi.str(getContext(), "MokaExportFailed")).show();
            }
        } else if (requestCode == REQ_IMPORT_MOKASET) {
            try (InputStream in = getParentActivity().getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    return;
                }
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0 && baos.size() < 2 * 1024 * 1024) {
                    baos.write(buf, 0, n);
                }
                final String json = new String(baos.toByteArray(), StandardCharsets.UTF_8);
                MokagramPresetCodec.ParseResult preview = MokagramSettings.previewMokaset(json);
                if (!preview.ok) {
                    String errMsg = resolveImportError(getContext(), preview.errorCode);
                    BulletinFactory.of(this).createErrorBulletin(errMsg).show();
                    return;
                }
                showImportConfirmDialog(json, preview.summary);
            } catch (Throwable e) {
                FileLog.e(e);
                BulletinFactory.of(this).createErrorBulletin(MokaUi.str(getContext(), "MokaImportFailed")).show();
            }
        }
    }

    private void showImportConfirmDialog(String json, MokagramPresetCodec.ImportSummary summary) {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        String msg = String.format(
            Locale.getDefault(),
            MokaUi.str(ctx, "MokaImportSummaryFmt"),
            summary.changed,
            summary.unknown,
            summary.invalid
        );
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle(MokaUi.str(ctx, "MokaImportPreviewTitle"));
        builder.setMessage(msg);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(MokaUi.str(ctx, "MokaImportApply"), (d, w) -> {
            MokagramSettings.importMokaset(json);
            requestRefresh();
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, MokaUi.str(ctx, "MokaImportDone")).show();
        });
        builder.show();
    }

    private static String resolveImportError(Context ctx, String code) {
        if (MokagramPresetCodec.ERR_WRONG_FORMAT.equals(code)) {
            return MokaUi.str(ctx, "MokaImportErrFormat");
        }
        if (MokagramPresetCodec.ERR_NEWER_VERSION.equals(code)) {
            return MokaUi.str(ctx, "MokaImportErrVersion");
        }
        if (MokagramPresetCodec.ERR_NO_VALUES.equals(code)) {
            return MokaUi.str(ctx, "MokaImportErrValues");
        }
        return MokaUi.str(ctx, "MokaImportErrNotObject");
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == -9105) {
            presentFragment(MokagramQuoteActivity.sample(currentAccount, getContext()));
            return;
        }
        Context c = getContext();
        if (item.id == -9118) {
            long owner = getUserConfig().getClientUserId();
            boolean enable = !NoelFrame.published(owner);
            showDialog(new AlertDialog.Builder(c).setTitle(MokaUi.str(c, "MokaNoelPublic"))
                    .setMessage(MokaUi.str(c, enable ? "MokaNoelEnable" : "MokaNoelDisable"))
                    .setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
                        if (getUserConfig().getClientUserId() != owner) return;
                        NoelFrame.publish(owner, enable, ok -> {
                            if (!ok) android.widget.Toast.makeText(c, MokaUi.str(c, "MokaUploadFailed"), 1).show();
                            if (listView != null) requestRefresh();
                        });
                    }).setNegativeButton(LocaleController.getString(R.string.Cancel), null).create());
            return;
        }
        if (item.id == -9106 || item.id == -9107) {
            long owner = getUserConfig().getClientUserId();
            boolean publish = item.id == -9107;
            if (!publish && BannerSync.enabled(owner)) {
                BannerSync.enable(owner,false);
                listView.adapter.update(true);
                return;
            }
            showDialog(new AlertDialog.Builder(c).setTitle(MokaUi.str(c,publish ? "MokaPublishCover":"MokaCloudOff"))
                    .setMessage(MokaUi.str(c,publish ? "MokaPublishAsk":"MokaCloudAsk"))
                    .setPositiveButton(LocaleController.getString(R.string.OK),(d,i) -> {
                        if (getUserConfig().getClientUserId()!=owner) return;
                        if (publish) BannerSync.publish(owner,MokaAppearance.local(owner),ok ->
                                android.widget.Toast.makeText(c,MokaUi.str(c,ok ? "MokaPublished":"MokaUploadFailed"),1).show());
                        else { BannerSync.enable(owner,true); listView.adapter.update(true); }
                    }).setNegativeButton(LocaleController.getString(R.string.Cancel),null).create());
            return;
        }
        if (item.id == -9103) {
            showDialog(new AlertDialog.Builder(c).setTitle(MokaUi.str(c, "MokaLocalCover"))
                    .setItems(new String[]{MokaUi.str(c, "MokaCoverFile"), MokaUi.str(c, "MokaCoverReset")}, (dialog, index) -> {
                        if (index == 0) {
                            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                    .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/mp4"}), 9103);
                        } else saveCover(null);
                    }).create());
        } else if (item.id == -9104) {
            showDialog(new AlertDialog.Builder(c).setTitle(MokaUi.str(c, "MokaCardTheme"))
                    .setItems(new String[]{MokaUi.str(c, "MokaStockCard"), MokaUi.str(c, "MokaGraphiteCard"),
                            MokaUi.str(c, "MokaJadeCard"), MokaUi.str(c, "MokaCopperCard")}, (dialog, index) -> {
                        MokaAppearance.selectCard(getUserConfig().getClientUserId(), index);
                        showSaved(true);
                    }).create());
        }
    }

    private void saveCover(Uri uri) {
        MokaAppearance.save(getUserConfig().getClientUserId(), uri, this::showSaved);
    }

    private void showSaved(boolean ok) {
        if (ok && listView != null) listView.adapter.update(true);
        if (getParentActivity() != null && fragmentView != null) {
            android.widget.Toast.makeText(getContext(), MokaUi.str(getContext(), ok ? "MokaLookSaved" : "MokaCoverError"),
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
