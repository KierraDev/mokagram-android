// This file is part of mokaGram. SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.mokagram.MokaPlugins;
import org.telegram.messenger.mokagram.MokaPluginCatalog;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

public final class MokaPluginsActivity extends UniversalFragment {
    private static final int PICK = 8723;
    private JSONArray plugins;
    private boolean loading;

    private String tr(String name) { return MokaUi.str(getContext(), "Moka"+name); }
    @Override protected CharSequence getTitle() { return tr("CatPlugins"); }

    @Override public View createView(android.content.Context ctx) {
        View root = super.createView(ctx);
        listView.setSections(AndroidUtilities.dp(14), AndroidUtilities.dp(22), false);
        return root;
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        plugins = MokaPlugins.all(currentAccount);
        items.add(UItem.asHeader("Python 3.12"));
        items.add(UItem.asButton(1, R.drawable.msg_add, tr("ImportPy")).accent());
        items.add(UItem.asButton(2, R.drawable.msg_text_outlined, tr("ExamplePy")));
        items.add(UItem.asShadow(tr("PythonTrust")));
        if (plugins.length() > 0) items.add(UItem.asHeader(tr("InstalledPy")));
        for (int i = 0; i < plugins.length(); i++) {
            JSONObject p = plugins.optJSONObject(i);
            items.add(UItem.asCheck(i + 10, p.optString("title") + "  " + p.optString("version")).setChecked(p.optBoolean("enabled")));
            if (p.optBoolean("enabled")) {
                items.add(UItem.asButton(100 + i, R.drawable.msg_text_outlined, tr("TryPy")));
            }
            items.add(UItem.asShadow(commands(p)));
        }
        items.add(UItem.asShadow(tr("UsePy")));
        items.add(UItem.asHeader(tr("CatalogPy")));
        for (int i = 0; i < MokaPluginCatalog.ENTRIES.length; i++) {
            MokaPluginCatalog.Entry entry = MokaPluginCatalog.ENTRIES[i];
            boolean installed = false;
            for (int k = 0; k < plugins.length(); k++) {
                if (entry.id.equals(plugins.optJSONObject(k).optString("id"))) installed = true;
            }
            if (!installed) items.add(UItem.asButton(200 + i, R.drawable.msg_download, tr("Catalog" + i) + "  " + entry.version));
        }
        items.add(UItem.asShadow(tr("CatalogDetail") + "\n" + tr("CatalogExamples")));
        items.add(UItem.asShadow(tr("CatalogUnsupported")));
    }

    private String commands(JSONObject p) {
        StringBuilder text = new StringBuilder();
        JSONArray names = p.optJSONArray("commands");
        for (int i = 0; i < names.length(); i++) {
            if (i != 0) text.append("    ");
            text.append(".p ").append(names.optString(i));
        }
        return text.toString();
    }

    private void save() {
        MokaPlugins.save(currentAccount, plugins);
        listView.adapter.update(false);
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == 1) {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK);
        } else if (item.id == 2) {
            read(null);
        } else if (item.id >= 200 && item.id < 200 + MokaPluginCatalog.ENTRIES.length) {
            if (loading) return;
            loading = true;
            Toast.makeText(getContext(), tr("CatalogLoading"), Toast.LENGTH_SHORT).show();
            MokaPluginCatalog.ENTRIES[item.id - 200].fetch(info -> {
                if (isFinished || getParentActivity() == null) return;
                if (info == null) fail("MokaCatalogError");
                else preview(info);
            });
        } else if (item.id >= 100) {
            JSONObject plugin = plugins.optJSONObject(item.id - 100);
            if (plugin == null || !plugin.optBoolean("enabled")) return;
            JSONArray names = plugin.optJSONArray("commands");
            String[] options = new String[names.length()];
            for (int i = 0; i < options.length; i++) options[i] = names.optString(i);
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(tr("TryPy"))
                    .setItems(options, (dialog, index) -> tryCommand(options[index])).create());
        } else if (item.id >= 10) {
            JSONObject p = plugins.optJSONObject(item.id - 10);
            if (p == null) return;
            try {
                p.put("enabled", !p.optBoolean("enabled"));
                save();
            } catch (Exception e) { fail(); }
        }
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int i = item.id - 10;
        JSONObject p = plugins.optJSONObject(i);
        if (p == null) return false;
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(p.optString("title"));
        b.setMessage(p.optString("source"));
        b.setPositiveButton(LocaleController.getString(R.string.Delete), (d, w) -> {
            plugins.remove(i);
            save();
        });
        b.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(b.create());
        return true;
    }

    @Override public void onActivityResultFragment(int request, int result, Intent data) {
        super.onActivityResultFragment(request, result, data);
        if (request == PICK && result == Activity.RESULT_OK && data != null && data.getData() != null
                && "content".equals(data.getData().getScheme())) read(data.getData());
    }

    private void tryCommand(String name) {
        android.widget.EditText text = new android.widget.EditText(getParentActivity());
        text.setHint(tr("TryArgPy"));
        text.setTextColor(getThemedColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack));
        text.setHintTextColor(getThemedColor(org.telegram.ui.ActionBar.Theme.key_dialogTextGray));
        text.setTextSize(16);
        text.setPadding(AndroidUtilities.dp(22), AndroidUtilities.dp(12), AndroidUtilities.dp(22), AndroidUtilities.dp(12));
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4096)});
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(".p " + name).setView(text)
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .setPositiveButton(tr("TryPy"), (d, w) -> MokaPlugins.run(currentAccount, name, text.getText().toString(), (result, errorKey) -> {
                    if (getParentActivity() == null || isFinished) return;
                    if (errorKey != null) { fail(errorKey); return; }
                    showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(tr("ResultPy"))
                            .setMessage(result).setPositiveButton(LocaleController.getString(R.string.OK), null).create());
                })).create());
    }

    private void fail() { fail("MokaPluginError"); }

    private void fail(String key) {
        loading = false;
        if (getParentActivity() != null) Toast.makeText(getContext(), MokaUi.str(getContext(), key), Toast.LENGTH_LONG).show();
    }

    private void read(Uri uri) {
        if (loading) return;
        loading = true;
        android.content.Context context = getContext().getApplicationContext();
        Utilities.globalQueue.postRunnable(() -> {
            try (InputStream input = uri == null ? context.getAssets().open("moka_case.py")
                    : context.getContentResolver().openInputStream(uri)) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                for (int n; (n = input.read(buf)) >= 0;) {
                    if (bytes.size() + n > 65536) throw new java.io.IOException();
                    bytes.write(buf, 0, n);
                }
                MokaPlugins.inspect(bytes.toString("UTF-8"), this::preview);
            } catch (Exception invalid) {
                AndroidUtilities.runOnUIThread(() -> fail("MokaPluginRead"));
            }
        });
    }

    private void preview(JSONObject p) {
        loading = false;
        if (isFinished || getParentActivity() == null) return;
        if (p == null) { fail(); return; }
        if (plugins.length() >= 32) { fail("MokaPluginLimit"); return; }
        JSONArray names = p.optJSONArray("commands");
        for (int i = 0; i < plugins.length(); i++) {
            JSONObject old = plugins.optJSONObject(i);
            if (old.optString("id").equals(p.optString("id"))) { fail("MokaPluginDuplicate"); return; }
            for (int n = 0; n < names.length(); n++) {
                if (old.optJSONArray("commands").toString().contains(JSONObject.quote(names.optString(n)))) {
                    fail("MokaPluginDuplicate");
                    return;
                }
            }
        }
        AlertDialog.Builder b = new AlertDialog.Builder(getParentActivity());
        b.setTitle(p.optString("title"));
        b.setMessage(tr("PythonTrust") + "\n\n" + commands(p) + "\n\n" + p.optString("source"));
        b.setPositiveButton(tr("InstallPy"), (d, w) -> { plugins.put(p); save(); });
        b.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(b.create());
    }
}
