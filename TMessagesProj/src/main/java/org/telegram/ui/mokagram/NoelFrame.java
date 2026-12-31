package org.telegram.ui.mokagram;

import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.mokagram.MokagramSettings;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.DialogCell;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.RLottieDrawable;

import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import javax.net.ssl.HttpsURLConnection;

public final class NoelFrame {
    private static final String HASH = "9fb4cdcee816e5c82e1acaf82bcb92ac69436a0002b105e1a2cdb1a9161110ec";
    private static final Set<Long> owners = new HashSet<>();
    private static final WeakHashMap<View, Boolean> waiting = new WeakHashMap<>();
    private static long refreshAt, retryAt;
    private static boolean loading, updating;
    private static RLottieDrawable animation;

    private NoelFrame() {}

    static boolean published(long id) {
        return owners.contains(id);
    }

    static void refresh(Runnable done) {
        if (updating) return;
        refreshAt = SystemClock.elapsedRealtime() + 60000;
        Utilities.globalQueue.postRunnable(() -> {
            Set<Long> ids = new HashSet<>();
            try {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                BannerSync.read("/noel", data, 1024 * 1024);
                JSONArray list = new JSONObject(data.toString("UTF-8")).getJSONArray("users");
                for (int i = 0; i < list.length(); ++i) ids.add(list.getLong(i));
            } catch (Exception e) {
                return;
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (updating) return;
                owners.clear();
                owners.addAll(ids);
                invalidateWaiting();
                if (done != null) done.run();
            });
        });
    }

    static void publish(long id, boolean enabled, Consumer<Boolean> done) {
        if (updating || id <= 0) return;
        updating = true;
        Utilities.globalQueue.postRunnable(() -> {
            HttpsURLConnection connection = null;
            boolean success = false;
            try {
                connection = BannerSync.connect(enabled ? "/noel/on" : "/noel/off");
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Authorization", "Bearer " + BannerSync.device(id));
                connection.setFixedLengthStreamingMode(0);
                connection.setDoOutput(true);
                connection.getOutputStream().close();
                success = connection.getResponseCode() == 200;
            } catch (IOException ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
            final boolean ok = success;
            AndroidUtilities.runOnUIThread(() -> {
                updating = false;
                if (ok) {
                    if (enabled) owners.add(id);
                    else owners.remove(id);
                }
                done.accept(ok);
            });
        });
    }

    private static void invalidateWaiting() {
        for (View view : waiting.keySet()) if (view != null) view.invalidate();
        waiting.clear();
    }

    private static File download() throws Exception {
        File file = new File(ApplicationLoader.applicationContext.getCacheDir(), "noel-9fb4cdce.tgs");
        boolean cached = file.isFile() && file.length() == 70122;
        byte[] bytes = new byte[70122];
        HttpsURLConnection connection = null;
        try {
            if (!cached) {
                connection = (HttpsURLConnection) new URL("https://2.26.255.7/v1/frames/noel-9fb4cdce.tgs").openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(10000);
                if (connection.getResponseCode() != 200) throw new IOException();
            }
            try (DataInputStream in = new DataInputStream(cached ? new FileInputStream(file) : connection.getInputStream())) {
                in.readFully(bytes);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        for (int i = 0; i < digest.length; i++) {
            if ((digest[i] & 255) != Integer.parseInt(HASH.substring(i*2, i*2+2), 16)) {
                if (cached) file.delete();
                throw new IOException();
            }
        }
        if (!cached) try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(bytes);
        }
        return file;
    }

    public static void draw(Canvas canvas, ImageReceiver receiver, TLRPC.User user) {
        draw(canvas, receiver, user, receiver.getParentView(), 1f);
    }

    public static void draw(Canvas canvas, ImageReceiver receiver, TLRPC.User user, View view, float opacity) {
        if (user == null || user.bot || view == null || view instanceof ChatMessageCell
                || !MokagramSettings.getBool("look.noel") || receiver.getImageWidth() <= 0) return;
        // Saved Messages may reuse the self user and a recycled receiver.
        if (user.self && view instanceof DialogCell && ((DialogCell) view).getDialogId() == user.id) return;
        if (receiver.getStaticThumb() instanceof AvatarDrawable) {
            int type = ((AvatarDrawable) receiver.getStaticThumb()).getAvatarType();
            if (type == AvatarDrawable.AVATAR_TYPE_SAVED || type == AvatarDrawable.AVATAR_TYPE_MY_NOTES) return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now >= refreshAt && !updating) refresh(null);
        if (!user.self && !owners.contains(user.id)) {
            waiting.put(view, true);
            return;
        }
        if (animation == null) {
            waiting.put(view, true);
            if (loading || now < retryAt) return;
            loading = true;
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    File file = download();
                    AndroidUtilities.runOnUIThread(() -> {
                        animation = new RLottieDrawable(file, null, 320, 320, null, false, null, 0, false);
                        animation.setAutoRepeat(1);
                        loading = false;
                        invalidateWaiting();
                    });
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() -> {
                        loading = false;
                        retryAt = SystemClock.elapsedRealtime() + 30000;
                    });
                }
            });
            return;
        }
        int cx = Math.round(receiver.getImageX() + receiver.getImageWidth() / 2);
        int cy = Math.round(receiver.getImageY() + receiver.getImageHeight() / 2);
        int half = Math.round(receiver.getImageWidth() * .614f);
        animation.setMasterParent(view);
        animation.setBounds(cx-half, cy-half, cx+half, cy+half);
        animation.setAlpha(Math.round(receiver.getAlpha() * opacity * 255));
        if (!animation.isRunning()) animation.start();
        animation.draw(canvas);
        if (view.isShown()) view.postInvalidateOnAnimation();
    }
}
