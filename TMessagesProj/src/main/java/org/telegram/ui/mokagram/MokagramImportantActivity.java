// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.IconBackgroundColors;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.SettingsActivity;

import java.util.ArrayList;

/**
 * Important / Support / Links / Attribution screen matching PC MokagramImportant.
 */
public final class MokagramImportantActivity extends UniversalFragment {
    @Override
    public void onTransitionAnimationStart(boolean isOpen, boolean backward) {
        super.onTransitionAnimationStart(isOpen, backward);
        if (isOpen && !backward) MokaUi.enterRowsAtLayout(listView);
    }

    private static final int ID_PAY_OZON = 1;
    private static final int ID_PAY_CRYPTOBOT = 2;
    private static final int ID_PAY_XROCKET = 3;
    private static final int ID_PAY_STARS = 4;
    private static final int ID_BADGE_HOW = 5;
    private static final int ID_CHANNEL = 10;
    private static final int ID_FORUM = 11;
    private static final int ID_DESKTOP = 12;
    private static final int ID_ANDROID_SRC = 13;
    private static final int ID_AUTHOR = 14;

    @Override
    public View createView(Context context) {
        View root = super.createView(context);
        listView.setSections(dp(MokaUi.OUTER_SIDE_DP), dp(MokaUi.CARD_RADIUS_DP), false);
        actionBar.setCastShadows(false);
        return root;
    }

    @Override
    protected CharSequence getTitle() {
        return MokaUi.str(getContext(), "MokaCatImportant");
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        Context ctx = getContext();
        items.add(UItem.asHeader(MokaUi.str(ctx, "MokaSupportProject")));
        items.add(UItem.asCustom(ID_PAY_OZON, makeSupportRow(ctx, R.drawable.moka_support_ozon, MokaUi.str(ctx, "MokaPayOzon"), "https://t.me/mokagent?start=pay_ozon")));
        items.add(UItem.asCustom(ID_PAY_CRYPTOBOT, makeSupportRow(ctx, R.drawable.moka_support_cryptobot, MokaUi.str(ctx, "MokaPayCryptoBot"), "https://t.me/mokagent?start=pay_cryptobot")));
        items.add(UItem.asCustom(ID_PAY_XROCKET, makeSupportRow(ctx, R.drawable.moka_support_xrocket, MokaUi.str(ctx, "MokaPayXRocket"), "https://t.me/mokagent?start=pay_xrocket")));
        items.add(UItem.asCustom(ID_PAY_STARS, makeSupportRow(ctx, R.drawable.moka_support_stars, MokaUi.str(ctx, "MokaPayStars"), "https://t.me/mokagent?start=pay_stars")));
        items.add(UItem.asButton(ID_BADGE_HOW, R.drawable.msg_info, MokaUi.str(ctx, "MokaSupportBadgeHow")));
        items.add(UItem.asShadow(MokaUi.str(ctx, "MokaSupportDesc")));

        items.add(UItem.asHeader(MokaUi.str(ctx, "MokaCommunityTitle")));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_CHANNEL, IconBackgroundColors.BLUE.top, IconBackgroundColors.BLUE.bottom, R.drawable.settings_chat, MokaUi.str(ctx, "MokaChannel")));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_FORUM, IconBackgroundColors.PURPLE.top, IconBackgroundColors.PURPLE.bottom, R.drawable.settings_chat, MokaUi.str(ctx, "MokaForum")));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_AUTHOR, IconBackgroundColors.GREEN.top, IconBackgroundColors.GREEN.bottom, R.drawable.settings_account, LocaleController.getString(R.string.MokagramAuthor)));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_DESKTOP, IconBackgroundColors.BLUE_DEEP.top, IconBackgroundColors.BLUE_DEEP.bottom, R.drawable.settings_data, MokaUi.str(ctx, "MokaDesktopSource")));
        items.add(SettingsActivity.SettingCell.Factory.of(ID_ANDROID_SRC, IconBackgroundColors.GRAY.top, IconBackgroundColors.GRAY.bottom, R.drawable.settings_data, LocaleController.getString(R.string.MokagramSource)));
        items.add(UItem.asShadow(LocaleController.getString(R.string.MokagramAttribution)));
    }

    private View makeSupportRow(Context context, int drawableRes, String title, String url) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(11), dp(14), dp(11));

        ImageView icon = new ImageView(context);
        Drawable d = ContextCompat.getDrawable(context, drawableRes);
        icon.setImageDrawable(d);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(icon, LayoutHelper.createLinear(30, 30, 0, 0, 12, 0));

        TextView tv = new TextView(context);
        tv.setText(title);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        tv.setTypeface(AndroidUtilities.bold());
        tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
        row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(context);
        chevron.setImageResource(R.drawable.msg_arrowright);
        chevron.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourceProvider));
        row.addView(chevron, LayoutHelper.createLinear(20, 20));

        row.setOnClickListener(v -> Browser.openUrl(getParentActivity(), url));
        return row;
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_BADGE_HOW) {
            MokaUi.showSupportDialog(this);
        } else if (item.id == ID_CHANNEL) {
            Browser.openUrl(getParentActivity(), "https://t.me/mokagram");
        } else if (item.id == ID_FORUM) {
            Browser.openUrl(getParentActivity(), "https://t.me/mokaforum");
        } else if (item.id == ID_AUTHOR) {
            Browser.openUrl(getParentActivity(), "https://t.me/ecronx");
        } else if (item.id == ID_DESKTOP) {
            Browser.openUrl(getParentActivity(), "https://github.com/ecronxy/mokagram");
        } else if (item.id == ID_ANDROID_SRC) {
            Browser.openUrl(getParentActivity(), "https://github.com/ecronxy/mokagram-android");
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
