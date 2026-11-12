// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.mokagram.MokagramSettings;
import org.telegram.messenger.mokagram.QuoteRenderer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Quote image builder & customizer matching Desktop mokagram_quote.cpp.
 */
public final class MokagramQuoteActivity extends BaseFragment {
    private final long dialogId;
    private final List<MessageObject> sourceMessages;

    private final QuoteRenderer.Options opts = new QuoteRenderer.Options();
    private ImageView previewView;
    private Bitmap renderedBitmap;

    public MokagramQuoteActivity(long dialogId, List<MessageObject> messages) {
        this.dialogId = dialogId;
        List<MessageObject> sorted = new ArrayList<>(messages != null ? messages : Collections.emptyList());
        Collections.sort(sorted, (a, b) -> {
            int da = a.messageOwner != null ? a.messageOwner.date : 0;
            int db = b.messageOwner != null ? b.messageOwner.date : 0;
            if (da != db) {
                return Integer.compare(da, db);
            }
            return Integer.compare(a.getId(), b.getId());
        });
        this.sourceMessages = sorted;

        opts.dark = MokagramSettings.getInt("quote.theme") == 0;
        opts.namesMask = MokagramSettings.getInt("quote.names");
        opts.avatarsMask = MokagramSettings.getInt("quote.avatars");
        opts.showTime = MokagramSettings.get("quote.time", true);
        opts.gradientIndex = Math.max(0, Math.min(MokagramSettings.getInt("quote.gradient"), QuoteRenderer.GRADIENTS.length - 1));
        opts.watermark = MokagramSettings.getBool("quote.watermark");
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(MokaUi.str(context, "MokaQuoteTitle"));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider));

        ScrollView scroll = new ScrollView(context);
        LinearLayout previewBox = new LinearLayout(context);
        previewBox.setGravity(Gravity.CENTER);
        previewBox.setPadding(dp(16), dp(16), dp(16), dp(16));

        previewView = new ImageView(context);
        previewView.setAdjustViewBounds(true);
        previewView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewBox.addView(previewView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        scroll.addView(previewBox);
        root.addView(scroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider));
        panel.setPadding(dp(14), dp(10), dp(14), dp(14));

        HorizontalScrollView chipsScroll = new HorizontalScrollView(context);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        buildControlChips(context, chipsRow);
        chipsScroll.addView(chipsRow);
        panel.addView(chipsScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 10));

        LinearLayout actionsRow = new LinearLayout(context);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnSend = MokaUi.makePillButton(context, MokaUi.str(context, "MokaQuoteSend"), MokaUi.PILL_ACTIVE, resourceProvider);
        btnSend.setOnClickListener(v -> sendToChat());
        actionsRow.addView(btnSend, LayoutHelper.createLinear(0, 44, 1f, 0, 0, 8, 0));

        TextView btnSave = MokaUi.makePillButton(context, MokaUi.str(context, "MokaQuoteSave"), MokaUi.PILL_LIGHT, resourceProvider);
        btnSave.setOnClickListener(v -> saveToGallery());
        actionsRow.addView(btnSave, LayoutHelper.createLinear(0, 44, 1f, 0, 0, 8, 0));

        TextView btnShare = MokaUi.makePillButton(context, MokaUi.str(context, "MokaQuoteShare"), MokaUi.PILL_LIGHT, resourceProvider);
        btnShare.setOnClickListener(v -> shareImage());
        actionsRow.addView(btnShare, LayoutHelper.createLinear(0, 44, 1f));

        panel.addView(actionsRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        root.addView(panel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        renderPreview(context);
        fragmentView = root;
        return root;
    }

    private void buildControlChips(Context ctx, LinearLayout row) {
        row.removeAllViews();
        addChip(ctx, row, MokaUi.str(ctx, opts.dark ? "MokaQuoteDark" : "MokaQuoteLight"), () -> {
            opts.dark = !opts.dark;
            MokagramSettings.setInt("quote.theme", opts.dark ? 0 : 1);
            buildControlChips(ctx, row);
            renderPreview(ctx);
        });
        addChip(ctx, row, MokaUi.str(ctx, "MokaQuoteNames") + ": " + maskLabel(ctx, opts.namesMask), () -> {
            opts.namesMask = (opts.namesMask + 1) % 4;
            MokagramSettings.setInt("quote.names", opts.namesMask);
            buildControlChips(ctx, row);
            renderPreview(ctx);
        });
        addChip(ctx, row, MokaUi.str(ctx, "MokaQuoteAvatars") + ": " + maskLabel(ctx, opts.avatarsMask), () -> {
            opts.avatarsMask = (opts.avatarsMask + 1) % 4;
            MokagramSettings.setInt("quote.avatars", opts.avatarsMask);
            buildControlChips(ctx, row);
            renderPreview(ctx);
        });
        addChip(ctx, row, MokaUi.str(ctx, QuoteRenderer.GRADIENTS[opts.gradientIndex].titleRes), () -> {
            opts.gradientIndex = (opts.gradientIndex + 1) % QuoteRenderer.GRADIENTS.length;
            MokagramSettings.setInt("quote.gradient", opts.gradientIndex);
            buildControlChips(ctx, row);
            renderPreview(ctx);
        });
        addChip(ctx, row, MokaUi.str(ctx, "MokaQuoteTime") + ": " + (opts.showTime ? "ON" : "OFF"), () -> {
            opts.showTime = !opts.showTime;
            MokagramSettings.setBool("quote.time", opts.showTime);
            buildControlChips(ctx, row);
            renderPreview(ctx);
        });
        addChip(ctx, row, MokaUi.str(ctx, "MokaQuoteWatermark") + ": " + (opts.watermark ? "ON" : "OFF"), () -> {
            opts.watermark = !opts.watermark;
            MokagramSettings.setBool("quote.watermark", opts.watermark);
            buildControlChips(ctx, row);
            renderPreview(ctx);
        });
    }

    private String maskLabel(Context ctx, int mask) {
        switch (mask) {
            case QuoteRenderer.MASK_BLUR: return MokaUi.str(ctx, "MokaMaskBlur");
            case QuoteRenderer.MASK_PIXELATE: return MokaUi.str(ctx, "MokaMaskPixel");
            case QuoteRenderer.MASK_FILL: return MokaUi.str(ctx, "MokaMaskFill");
            default: return MokaUi.str(ctx, "MokaMaskNone");
        }
    }

    private void addChip(Context ctx, LinearLayout row, String label, Runnable onClick) {
        TextView chip = new TextView(ctx);
        chip.setText(label);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        chip.setTypeface(AndroidUtilities.bold());
        int fg = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider);
        int bg = Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourceProvider), 0.16f);
        chip.setTextColor(fg);
        chip.setPadding(dp(12), dp(7), dp(12), dp(7));
        chip.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), bg, Theme.multAlpha(fg, 0.15f)));
        chip.setOnClickListener(v -> onClick.run());
        row.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 8, 0));
    }

    private void renderPreview(Context ctx) {
        List<QuoteRenderer.Line> lines = collectLines(ctx);
        Bitmap bmp = QuoteRenderer.render(lines, opts);
        if (renderedBitmap != null && !renderedBitmap.isRecycled()) {
            renderedBitmap.recycle();
        }
        renderedBitmap = bmp;
        if (previewView != null) {
            previewView.setImageBitmap(bmp);
        }
    }

    private List<QuoteRenderer.Line> collectLines(Context ctx) {
        MessagesController mc = MessagesController.getInstance(currentAccount);
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        List<QuoteRenderer.Line> out = new ArrayList<>();
        long lastSender = 0;

        for (MessageObject msg : sourceMessages) {
            long senderId = msg.getFromChatId();
            if (senderId == 0) {
                senderId = dialogId;
            }
            String senderName = "";
            Bitmap avatar = null;
            if (senderId > 0) {
                TLRPC.User u = mc.getUser(senderId);
                senderName = u != null ? UserObject.getUserName(u) : String.valueOf(senderId);
                avatar = loadAvatar(u, null, senderId, senderName);
            } else {
                TLRPC.Chat ch = mc.getChat(-senderId);
                senderName = ch != null ? ch.title : String.valueOf(senderId);
                avatar = loadAvatar(null, ch, senderId, senderName);
            }

            QuoteRenderer.Line line = new QuoteRenderer.Line();
            line.name = senderName;
            line.nameColor = QuoteRenderer.nameColor(senderId);
            line.out = msg.isOutOwner();
            line.first = (senderId != lastSender);
            lastSender = senderId;
            line.avatar = line.first ? avatar : null;

            CharSequence txt = msg.messageText;
            if (!TextUtils.isEmpty(msg.caption)) {
                txt = msg.caption;
            }
            line.text = !TextUtils.isEmpty(txt) ? txt.toString() : MokaUi.str(ctx, "MokaQuoteAttachment");
            int sec = msg.messageOwner != null ? msg.messageOwner.date : 0;
            line.time = fmt.format(new Date(sec * 1000L));
            out.add(line);
        }
        return out;
    }

    private Bitmap loadAvatar(TLRPC.User user, TLRPC.Chat chat, long senderId, String title) {
        try {
            TLRPC.FileLocation loc = null;
            if (user != null && user.photo != null) {
                loc = user.photo.photo_small;
            } else if (chat != null && chat.photo != null) {
                loc = chat.photo.photo_small;
            }
            if (loc != null) {
                File f = FileLoader.getInstance(currentAccount).getPathToAttach(loc, true);
                if (f != null && f.exists()) {
                    Bitmap raw = BitmapFactory.decodeFile(f.getAbsolutePath());
                    if (raw != null) {
                        Bitmap circ = QuoteRenderer.makeCircleAvatar(raw, 80);
                        raw.recycle();
                        return circ;
                    }
                }
            }
            AvatarDrawable ad = new AvatarDrawable();
            if (user != null) {
                ad.setInfo(currentAccount, user);
            } else if (chat != null) {
                ad.setInfo(currentAccount, chat);
            } else {
                ad.setInfo(senderId, title, null);
            }
            Bitmap b = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            ad.setBounds(0, 0, 80, 80);
            ad.draw(c);
            Bitmap circ = QuoteRenderer.makeCircleAvatar(b, 80);
            b.recycle();
            return circ;
        } catch (Throwable ignore) {
            return null;
        }
    }

    private File writeTempPng() {
        Activity act = getParentActivity();
        if (act == null || renderedBitmap == null || renderedBitmap.isRecycled()) {
            return null;
        }
        try {
            File dir = new File(act.getCacheDir(), "quotes");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File out = new File(dir, "quote_" + System.currentTimeMillis() + ".png");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                renderedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            return out;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private void sendToChat() {
        File png = writeTempPng();
        if (png == null) {
            return;
        }
        SendMessagesHelper.prepareSendingPhoto(
            getAccountInstance(),
            png.getAbsolutePath(),
            null,
            dialogId,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            0,
            null,
            true,
            0,
            0,
            null
        );
        finishFragment();
    }

    private void saveToGallery() {
        Activity act = getParentActivity();
        File png = writeTempPng();
        if (act == null || png == null) {
            return;
        }
        MediaController.saveFile(png.getAbsolutePath(), act, 0, png.getName(), "image/png", uri -> {
            if (getParentActivity() != null) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, MokaUi.str(act, "MokaQuoteSaved")).show();
            }
        });
    }

    private void shareImage() {
        Activity act = getParentActivity();
        File png = writeTempPng();
        if (act == null || png == null) {
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".provider", png);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("image/png");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            act.startActivity(Intent.createChooser(intent, MokaUi.str(act, "MokaQuoteShare")));
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onFragmentDestroy() {
        if (renderedBitmap != null && !renderedBitmap.isRecycled()) {
            renderedBitmap.recycle();
            renderedBitmap = null;
        }
        super.onFragmentDestroy();
    }
}
