// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.mokagram.MokagramSettings;
import org.telegram.messenger.mokagram.QuickCommandsParser;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Manager UI for custom quick command aliases ("rm = del") and command reference.
 */
public final class CommandAliasesActivity extends UniversalFragment {
    @Override
    public void onTransitionAnimationStart(boolean isOpen, boolean backward) {
        super.onTransitionAnimationStart(isOpen, backward);
        if (isOpen && !backward) MokaUi.enterRowsAtLayout(listView);
    }

    private static final int ID_ADD = 1;
    private static final int ID_ALIAS = 2;

    @Override
    protected CharSequence getTitle() {
        return MokaUi.str(getContext(), "MokaAliasesTitle");
    }

    @Override
    public View createView(Context context) {
        View root = super.createView(context);
        listView.setSections(dp(MokaUi.OUTER_SIDE_DP), dp(MokaUi.CARD_RADIUS_DP), false);
        actionBar.setCastShadows(false);
        return root;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        Context ctx = getContext();
        items.add(UItem.asButton(ID_ADD, R.drawable.msg_add, MokaUi.str(ctx, "MokaAliasAdd")).accent());

        List<QuickCommandsParser.AliasEntry> aliases = QuickCommandsParser.parseAliases(MokagramSettings.getString("commands.aliases"));
        if (!aliases.isEmpty()) {
            items.add(UItem.asHeader(MokaUi.str(ctx, "MokaAliasesHeader")));
            for (int i = 0; i < aliases.size(); i++) {
                QuickCommandsParser.AliasEntry entry = aliases.get(i);
                UItem row = UItem.asButton(ID_ALIAS, "." + entry.alias, "." + entry.command);
                row.object = i;
                items.add(row);
            }
        }
        items.add(UItem.asShadow(MokaUi.str(ctx, "MokaAliasesNote")));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_ADD) {
            showAddDialog();
        } else if (item.id == ID_ALIAS && item.object instanceof Integer) {
            removeAt((Integer) item.object);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void showAddDialog() {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        List<String> commands = QuickCommandsParser.KNOWN_COMMANDS;
        CharSequence[] items = new CharSequence[commands.size()];
        for (int i = 0; i < commands.size(); i++) {
            items[i] = "." + commands.get(i);
        }
        AlertDialog.Builder pickCmd = new AlertDialog.Builder(ctx, resourceProvider);
        pickCmd.setTitle(MokaUi.str(ctx, "MokaAliasPickTarget"));
        pickCmd.setItems(items, (d, which) -> showAliasNameDialog(commands.get(which)));
        pickCmd.show();
    }

    private void showAliasNameDialog(String targetCommand) {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(8), dp(20), dp(4));

        EditText aliasEdit = new EditText(ctx);
        aliasEdit.setSingleLine(true);
        aliasEdit.setHint(MokaUi.str(ctx, "MokaAliasNameHint"));
        aliasEdit.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
        aliasEdit.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText, resourceProvider));
        layout.addView(aliasEdit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle("." + targetCommand);
        builder.setView(layout);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Save), (d, w) -> {
            String alias = aliasEdit.getText().toString().trim().toLowerCase(Locale.ROOT);
            while (alias.startsWith(".")) {
                alias = alias.substring(1);
            }
            final String cleanAlias = alias;
            if (TextUtils.isEmpty(cleanAlias) || cleanAlias.contains(" ") || cleanAlias.contains("=")) {
                BulletinFactory.of(this).createErrorBulletin(MokaUi.str(ctx, "MokaAliasInvalid")).show();
                return;
            }
            List<QuickCommandsParser.AliasEntry> current = new ArrayList<>(
                    QuickCommandsParser.parseAliases(MokagramSettings.getString("commands.aliases")));
            current.removeIf(e -> e.alias.equals(cleanAlias));
            current.add(new QuickCommandsParser.AliasEntry(cleanAlias, targetCommand));
            MokagramSettings.setString("commands.aliases", QuickCommandsParser.serializeAliases(current));
            listView.adapter.update(true);
        });
        builder.show();
    }

    private void removeAt(int index) {
        Context ctx = getParentActivity();
        if (ctx == null) {
            return;
        }
        List<QuickCommandsParser.AliasEntry> current = new ArrayList<>(
                QuickCommandsParser.parseAliases(MokagramSettings.getString("commands.aliases")));
        if (index < 0 || index >= current.size()) {
            return;
        }
        QuickCommandsParser.AliasEntry target = current.get(index);
        AlertDialog.Builder builder = new AlertDialog.Builder(ctx, resourceProvider);
        builder.setTitle(MokaUi.str(ctx, "MokaAliasesTitle"));
        builder.setMessage(MokaUi.str(ctx, "MokaDeleteConfirm") + " ." + target.alias + "?");
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.Delete), (d, w) -> {
            current.remove(index);
            MokagramSettings.setString("commands.aliases", QuickCommandsParser.serializeAliases(current));
            listView.adapter.update(true);
        });
        builder.show();
    }
}
