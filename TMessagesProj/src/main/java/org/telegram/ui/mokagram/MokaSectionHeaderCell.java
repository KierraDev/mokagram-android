// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

/**
 * Section header with optional "Reset" action on the right, matching PC AddSectionReset.
 */
public final class MokaSectionHeaderCell extends LinearLayout {
    private final TextView titleView;
    private final TextView resetView;
    private final Theme.ResourcesProvider resourcesProvider;

    public MokaSectionHeaderCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(18), dp(14), dp(14), dp(6));

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setMaxLines(2);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(titleView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

        resetView = new TextView(context);
        resetView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        resetView.setTypeface(AndroidUtilities.bold());
        resetView.setPadding(dp(10), dp(4), dp(10), dp(4));
        resetView.setVisibility(View.GONE);
        addView(resetView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));

        updateColors();
    }

    public void updateColors() {
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
        int accent = MokaUi.accentColor(resourcesProvider);
        resetView.setTextColor(accent);
        resetView.setBackground(Theme.createSimpleSelectorRoundRectDrawable(
            dp(12), Theme.multAlpha(accent, 0.12f), Theme.multAlpha(accent, 0.24f)));
    }

    public void bind(String title, boolean showReset, OnClickListener onReset) {
        titleView.setText(title != null ? title : "");
        resetView.setText(MokaUi.str(getContext(), "MokaReset"));
        resetView.setVisibility(showReset && onReset != null ? View.VISIBLE : View.GONE);
        resetView.setOnClickListener(onReset);
        updateColors();
    }
}
