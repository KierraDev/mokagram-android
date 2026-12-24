// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.messenger.mokagram.MokagramSettingsRegistry;
import org.telegram.messenger.mokagram.PackIcons;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Root mokaGram hub matching Desktop MokagramSettings (categories, global search, links, attribution).
 */
public final class MokagramSettingsActivity extends UniversalFragment {
    private static final int ID_CHANNEL = 200;
    private static final int ID_FORUM = 201;
    private static final int ID_DESKTOP = 202;
    private static final int ID_ANDROID_SRC = 203;
    private static final int ID_AUTHOR = 204;

    private String searchQuery = "";
    private final Runnable updateResults = () -> {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
            listView.scrollToPosition(0);
        }
    };

    private void filter(String query) {
        if (searchQuery.equals(query)) return;
        searchQuery = query;
        AndroidUtilities.cancelRunOnUIThread(updateResults);
        AndroidUtilities.runOnUIThread(updateResults, query.isEmpty() ? 0 : 110);
    }

    private final Runnable packListener = () -> {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
        }
    };

    @Override
    public boolean onFragmentCreate() {
        PackIcons.getInstance().addListener(packListener);
        PackIcons.getInstance().ensure(currentAccount);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        AndroidUtilities.cancelRunOnUIThread(updateResults);
        PackIcons.getInstance().removeListener(packListener);
        super.onFragmentDestroy();
    }

    @Override
    public void onTransitionAnimationStart(boolean isOpen, boolean backward) {
        super.onTransitionAnimationStart(isOpen, backward);
        if (isOpen && !backward) MokaUi.enterRowsAtLayout(listView);
    }

    @Override
    public View createView(Context context) {
        View root = super.createView(context);
        listView.setSections(dp(MokaUi.OUTER_SIDE_DP), dp(MokaUi.CARD_RADIUS_DP), false);
        actionBar.setCastShadows(false);

        ActionBarMenu menu = actionBar.createMenu();
        ActionBarMenuItem searchItem = menu.addItem(0, R.drawable.outline_header_search, resourceProvider)
            .setIsSearchField(true)
            .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                @Override
                public void onSearchCollapse() {
                    filter("");
                }

                @Override
                public void onTextChanged(EditText editText) {
                    filter(editText.getText().toString());
                }
            });
        searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search));
        return root;
    }

    @Override
    protected CharSequence getTitle() {
        return MokaUi.str(getContext(), "MokagramHubTitle");
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        Context ctx = getContext();
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);

        if (!TextUtils.isEmpty(q)) {
            boolean any = false;
            for (MokagramSettingsRegistry.Entry entry : MokagramSettingsRegistry.entries()) {
                if (entry.hidden) {
                    continue;
                }
                String title = MokaUi.str(ctx, entry.titleRes);
                String desc = MokaUi.str(ctx, entry.descriptionRes);
                String sec = MokaUi.str(ctx, entry.sectionTitleRes);
                if (title.toLowerCase(Locale.ROOT).contains(q)
                        || desc.toLowerCase(Locale.ROOT).contains(q)
                        || sec.toLowerCase(Locale.ROOT).contains(q)
                        || entry.key.toLowerCase(Locale.ROOT).contains(q)) {
                    MokaSettingRowCell cell = new MokaSettingRowCell(ctx, resourceProvider);
                    cell.bind(entry, searchQuery, null, () -> {
                        org.telegram.messenger.mokagram.MokagramAppearance.onSettingChanged(entry.key);
                        if (entry.requiresRestart) MokaUi.scheduleRestartPrompt(this);
                        listView.adapter.update(false);
                    }, v -> {
                        presentFragment(new MokagramCategoryActivity(entry.category, searchQuery));
                    });
                    items.add(UItem.asCustom(cell));
                    any = true;
                }
            }
            if (!any) {
                items.add(UItem.asShadow(MokaUi.str(ctx, "MokaSearchNoResults")));
            }
            return;
        }

        items.add(UItem.asCustom(shortcuts(ctx)));
        items.add(UItem.asShadow(null));
        MokagramSettingsRegistry.CategoryMeta important = MokagramSettingsRegistry.findCategory(MokagramSettingsRegistry.CAT_IMPORTANT);
        if (important != null) {
            items.add(UItem.asCustom(makeCategoryRow(ctx, important)));
        }
        items.add(UItem.asShadow(null));

        for (MokagramSettingsRegistry.CategoryMeta cat : MokagramSettingsRegistry.categories()) {
            if (MokagramSettingsRegistry.CAT_IMPORTANT.equals(cat.id)) {
                continue;
            }
            if (MokagramSettingsRegistry.CAT_PRIVACY.equals(cat.id)
                    || MokagramSettingsRegistry.CAT_SYSTEM.equals(cat.id)) {
                items.add(UItem.asShadow(null));
            }
            items.add(UItem.asCustom(makeCategoryRow(ctx, cat)));
        }
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(MokaUi.str(ctx, "MokaCommunityTitle")));
        items.add(UItem.asCustom(makeLinkRow(ctx, ID_CHANNEL, MokaUi.str(ctx, "MokaChannel"), "📢", 0xff0a84ff, "https://t.me/mokagram")));
        items.add(UItem.asCustom(makeLinkRow(ctx, ID_FORUM, MokaUi.str(ctx, "MokaForum"), "💬", 0xff5e5ce6, "https://t.me/mokaforum")));
        items.add(UItem.asCustom(makeLinkRow(ctx, ID_AUTHOR, LocaleController.getString(R.string.MokagramAuthor), "👤", 0xff34c759, "https://t.me/ecronx")));
        items.add(UItem.asCustom(makeLinkRow(ctx, ID_DESKTOP, MokaUi.str(ctx, "MokaDesktopSource"), "🔗", 0xff2a64c8, "https://github.com/ecronxy/mokagram")));
        items.add(UItem.asCustom(makeLinkRow(ctx, ID_ANDROID_SRC, LocaleController.getString(R.string.MokagramSource), "📄", 0xff8e8e93, "https://github.com/ecronxy/mokagram-android")));
        items.add(UItem.asShadow(LocaleController.getString(R.string.MokagramAttribution)));
    }

    private View shortcuts(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(6), dp(6), dp(6));
        row.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        shortcut(row, R.drawable.bot_music, "MokaMusicHubTitle", v -> MokagramPlayerActivity.open(this));
        shortcut(row, R.drawable.msg_channel, "MokaFeedTitle", v -> presentFragment(new MokagramFeedActivity()));
        shortcut(row, R.drawable.msg_theme, "MokaShortcutLook",
                v -> presentFragment(new MokagramCategoryActivity(MokagramSettingsRegistry.CAT_LOOK)));
        return row;
    }

    private void shortcut(LinearLayout row, int icon, String key, View.OnClickListener click) {
        Context context = row.getContext();
        TextView button = new TextView(context);
        button.setGravity(Gravity.CENTER);
        button.setText(MokaUi.str(context, key));
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        button.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
        button.setTypeface(AndroidUtilities.bold());
        button.setMaxLines(2);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setPadding(dp(3), dp(10), dp(3), dp(8));
        android.graphics.drawable.Drawable glyph = context.getDrawable(icon).mutate();
        glyph.setColorFilter(MokaUi.accentColor(resourceProvider), android.graphics.PorterDuff.Mode.SRC_IN);
        glyph.setBounds(0, 0, dp(24), dp(24));
        button.setCompoundDrawables(null, glyph, null, null);
        button.setCompoundDrawablePadding(dp(5));
        button.setBackground(MokaUi.roundRect(Theme.multAlpha(button.getCurrentTextColor(), .055f), 14));
        button.setOnClickListener(click);
        MokaUi.pressFeedback(button);
        row.addView(button, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f, 2, 0, 2, 0));
    }

    private View makeCategoryRow(Context ctx, MokagramSettingsRegistry.CategoryMeta cat) {
        return makeIconRow(
            ctx,
            MokaUi.str(ctx, cat.titleRes),
            cat.altEmoji,
            cat.id,
            cat.accentColor,
            !cat.availableOnAndroid ? MokaUi.str(ctx, "MokaComingSoon") : null,
            v -> {
                if (MokagramSettingsRegistry.CAT_PLUGINS.equals(cat.id)) {
                    presentFragment(new MokaPluginsActivity());
                } else if (MokagramSettingsRegistry.CAT_IMPORTANT.equals(cat.id)) {
                    presentFragment(new MokagramImportantActivity());
                } else {
                    presentFragment(new MokagramCategoryActivity(cat.id));
                }
            }
        );
    }

    private View makeLinkRow(Context ctx, int id, String title, String emoji, int color, String url) {
        return makeIconRow(ctx, title, emoji, String.valueOf(id), color, null, v -> Browser.openUrl(getParentActivity(), url));
    }

    private View makeIconRow(
            Context ctx,
            String title,
            String altEmoji,
            String iconKey,
            int plateColor,
            String badge,
            View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(11), dp(14), dp(11));
        row.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        FrameLayout plate = new FrameLayout(ctx);
        BackupImageView emojiView = new BackupImageView(ctx);
        emojiView.setAspectFit(true);
        ImageView fallback = new ImageView(ctx);
        int icon;
        switch (iconKey) {
            case "important": icon = R.drawable.msg_info; break;
            case "plugins": icon = R.drawable.msg_bot; break;
            case "look": icon = R.drawable.msg_theme; break;
            case "privacy": icon = R.drawable.menu_privacy; break;
            case "security": icon = R.drawable.msg_secret; break;
            case "history": icon = R.drawable.msg_delete; break;
            case "chats": icon = R.drawable.msg_message; break;
            case "music": icon = R.drawable.bot_music; break;
            case "system": icon = R.drawable.msg_settings; break;
            case "tools": icon = R.drawable.msg_edit; break;
            case "commands": icon = R.drawable.menu_reply; break;
            default: icon = R.drawable.msg_link;
        }
        fallback.setImageResource(icon);
        fallback.setColorFilter(0xffffffff);
        plate.addView(fallback, LayoutHelper.createFrame(20, 20, Gravity.CENTER));
        plate.addView(emojiView, LayoutHelper.createFrame(28, 28, Gravity.CENTER));
        if (PackIcons.getInstance().bindAlt(emojiView, altEmoji)) {
            emojiView.setVisibility(View.VISIBLE);
            fallback.setVisibility(View.GONE);
        } else {
            emojiView.setVisibility(View.GONE);
            fallback.setVisibility(View.VISIBLE);
            plate.setBackground(MokaUi.roundRect(plateColor, 8));
        }
        row.addView(plate, LayoutHelper.createLinear(30, 30, 0, 0, 12, 0));

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTypeface(AndroidUtilities.mokaRegular());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
        row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

        if (!TextUtils.isEmpty(badge)) {
            int gray = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourceProvider);
            TextView bv = new TextView(ctx);
            bv.setText(badge);
            bv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
            bv.setTypeface(AndroidUtilities.bold());
            bv.setTextColor(gray);
            bv.setPadding(dp(7), dp(2), dp(7), dp(2));
            bv.setBackground(MokaUi.roundRect(Theme.multAlpha(gray, 0.16f), 8));
            row.addView(bv, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 8, 0));
        }

        ImageView chevron = new ImageView(ctx);
        chevron.setScaleX(LocaleController.isRTL ? -1f : 1f);
        chevron.setImageResource(R.drawable.msg_arrowright);
        chevron.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourceProvider));
        row.addView(chevron, LayoutHelper.createLinear(20, 20));

        MokaUi.pressFeedback(row);
        row.setOnClickListener(onClick);
        return row;
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
