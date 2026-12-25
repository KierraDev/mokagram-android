// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Per-account SQLite storage for deleted messages and edit revisions.
 * Matches Desktop mokagram_history_store.cpp semantics.
 */
public final class MokaHistoryDatabase extends SQLiteOpenHelper {
    public static final int KIND_DELETED = 1;
    public static final int KIND_EDITED = 2;

    private static final int SCHEMA_VERSION = 1;
    private static final ConcurrentHashMap<Integer, MokaHistoryDatabase> INSTANCES = new ConcurrentHashMap<>();
    private static final ExecutorService IO_EXEC = Executors.newSingleThreadExecutor();

    public static final class Snapshot {
        public long dialogId;
        public int msgId;
        public int kind;
        public int rev;
        public int msgDate;
        public int eventDate;
        public long fromId;
        public String text = "";
        public String mediaDesc = "";
        public int replyTo;
    }

    private final int account;
    private final Set<String> editedKeysCache = Collections.synchronizedSet(new HashSet<>());
    private volatile boolean cacheWarmed = false;
    private int writeCounter = 0;

    private MokaHistoryDatabase(Context ctx, int account) {
        super(ctx, "mokagram_history_" + account + ".db", null, SCHEMA_VERSION);
        this.account = account;
        warmCacheAsync();
    }

    public static MokaHistoryDatabase getInstance(int account) {
        return INSTANCES.computeIfAbsent(account,
            a -> new MokaHistoryDatabase(ApplicationLoader.applicationContext, a));
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS history_msg ("
            + "dialog_id INTEGER NOT NULL,"
            + "msg_id INTEGER NOT NULL,"
            + "kind INTEGER NOT NULL,"
            + "rev INTEGER NOT NULL DEFAULT 0,"
            + "msg_date INTEGER NOT NULL DEFAULT 0,"
            + "event_date INTEGER NOT NULL DEFAULT 0,"
            + "from_id INTEGER NOT NULL DEFAULT 0,"
            + "text TEXT,"
            + "media_desc TEXT,"
            + "reply_to INTEGER NOT NULL DEFAULT 0,"
            + "PRIMARY KEY (dialog_id, kind, msg_id, rev)"
            + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_time ON history_msg(kind, event_date DESC, msg_id DESC)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_dialog ON history_msg(dialog_id, kind, event_date DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    public static boolean shouldSaveDeleted() {
        return MokagramSettings.getBool("history.save_deleted");
    }

    public static boolean shouldSaveEdited() {
        return MokagramSettings.getBool("history.save_edited");
    }

    public static boolean shouldShowGhost(int chatMode, boolean sent, MessageObject obj) {
        return shouldSaveDeleted() && MokagramSettings.getBool("history.show_ghosts")
                && chatMode == 0 && !sent && obj != null && !obj.isSending()
                && canKeepDeleted(obj.currentAccount, obj.getDialogId(), obj.messageOwner);
    }

    public static boolean shouldDimDeleted() {
        return MokagramSettings.get("history.dim_deleted", true);
    }

    private boolean isBotDialogIfFiltered(long dialogId) {
        if (MokagramSettings.getBool("history.save_for_bots")) {
            return false;
        }
        if (dialogId > 0) {
            TLRPC.User u = MessagesController.getInstance(account).getUser(dialogId);
            return u != null && u.bot;
        }
        return false;
    }

    private static boolean canKeepDeleted(int account, long dialogId, TLRPC.Message msg) {
        if (msg == null || msg.id <= 0 || dialogId == 0 || DialogObject.isEncryptedDialog(dialogId)
                || msg.action != null && !(msg.action instanceof TLRPC.TL_messageActionEmpty)
                || msg.noforwards || msg.ttl_period != 0 || MessageObject.isEphemeral(msg)
                || MessageObject.isSecretMedia(msg)
                || MessageObject.getMedia(msg) instanceof TLRPC.TL_messageMediaPaidMedia) {
            return false;
        }
        MessagesController controller = MessagesController.getInstance(account);
        if (controller.isPeerNoForwards(dialogId)) {
            return false;
        }
        if (MokagramSettings.getBool("history.save_for_bots")) {
            return true;
        }
        TLRPC.User peer = dialogId > 0 ? controller.getUser(dialogId) : null;
        TLRPC.User sender = msg.from_id instanceof TLRPC.TL_peerUser ? controller.getUser(msg.from_id.user_id) : null;
        return (peer == null || !peer.bot) && (sender == null || !sender.bot);
    }

    public void recordDeleted(long dialogId, TLRPC.Message msg) {
        if (!shouldSaveDeleted() || !canKeepDeleted(account, dialogId, msg)) {
            return;
        }
        Snapshot s = toSnapshot(dialogId, msg, KIND_DELETED, 0);
        if (TextUtils.isEmpty(s.text) && TextUtils.isEmpty(s.mediaDesc)) {
            return;
        }
        IO_EXEC.execute(() -> insertSnapshotSync(s, false));
    }

    /**
     * Must run inside storageQueue BEFORE putMessages overwrites messages_v2!
     */
    public void recordPreEditFromStorage(MessagesStorage storage, long dialogId, ArrayList<MessageObject> editedList) {
        if (!shouldSaveEdited() || storage == null || editedList == null || editedList.isEmpty()) {
            return;
        }
        if (isBotDialogIfFiltered(dialogId)) {
            return;
        }
        for (int i = 0; i < editedList.size(); i++) {
            MessageObject newObj = editedList.get(i);
            if (newObj == null || newObj.messageOwner == null || newObj.getId() <= 0) {
                continue;
            }
            TLRPC.Message oldMsg = readMessageSync(storage, dialogId, newObj.getId());
            if (oldMsg == null) {
                continue;
            }
            String oldText = safe(oldMsg.message);
            String newText = safe(newObj.messageOwner.message);
            String oldMedia = describeMedia(oldMsg);
            String newMedia = describeMedia(newObj.messageOwner);
            if (oldText.equals(newText) && oldMedia.equals(newMedia)) {
                continue;
            }
            Snapshot s = toSnapshot(dialogId, oldMsg, KIND_EDITED, -1);
            if (TextUtils.isEmpty(s.text) && TextUtils.isEmpty(s.mediaDesc)) {
                continue;
            }
            insertSnapshotSync(s, true);
            editedKeysCache.add(dialogId + ":" + s.msgId);
        }
    }

    private TLRPC.Message readMessageSync(MessagesStorage storage, long dialogId, int mid) {
        org.telegram.SQLite.SQLiteCursor cursor = null;
        try {
            cursor = storage.getDatabase().queryFinalized(
                "SELECT data FROM messages_v2 WHERE uid = " + dialogId + " AND mid = " + mid
            );
            if (cursor.next()) {
                NativeByteBuffer data = cursor.byteBufferValue(0);
                if (data != null) {
                    TLRPC.Message msg = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                    if (msg != null) {
                        msg.readAttachPath(data, org.telegram.messenger.UserConfig.getInstance(account).getClientUserId());
                    }
                    data.reuse();
                    return msg;
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return null;
    }

    public boolean hasRevisions(long dialogId, int msgId) {
        String k = dialogId + ":" + msgId;
        if (editedKeysCache.contains(k)) {
            return true;
        }
        if (cacheWarmed) {
            return false;
        }
        warmCacheAsync();
        return false;
    }

    public void warmCacheAsync() {
        if (cacheWarmed) {
            return;
        }
        IO_EXEC.execute(() -> {
            if (cacheWarmed) {
                return;
            }
            try (Cursor c = getReadableDatabase().rawQuery(
                    "SELECT DISTINCT dialog_id, msg_id FROM history_msg WHERE kind = ?",
                    new String[]{String.valueOf(KIND_EDITED)})) {
                while (c.moveToNext()) {
                    editedKeysCache.add(c.getLong(0) + ":" + c.getInt(1));
                }
                cacheWarmed = true;
            } catch (Throwable e) {
                FileLog.e(e);
            }
        });
    }

    public void loadRevisions(long dialogId, int msgId, Utilities.Callback<List<Snapshot>> cb) {
        IO_EXEC.execute(() -> {
            List<Snapshot> out = new ArrayList<>();
            try (Cursor c = getReadableDatabase().rawQuery(
                    "SELECT dialog_id, msg_id, kind, rev, msg_date, event_date, from_id, text, media_desc, reply_to "
                        + "FROM history_msg WHERE dialog_id = ? AND msg_id = ? AND kind = ? ORDER BY rev ASC",
                    new String[]{String.valueOf(dialogId), String.valueOf(msgId), String.valueOf(KIND_EDITED)})) {
                while (c.moveToNext()) {
                    out.add(fromCursor(c));
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> cb.run(out));
        });
    }

    public void loadByKind(int kind, long dialogId, String query, int limit, int offset, Utilities.Callback<List<Snapshot>> cb) {
        IO_EXEC.execute(() -> {
            List<Snapshot> out = new ArrayList<>();
            StringBuilder sql = new StringBuilder(
                "SELECT dialog_id, msg_id, kind, rev, msg_date, event_date, from_id, text, media_desc, reply_to FROM history_msg WHERE kind = ?"
            );
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(kind));
            if (dialogId != 0) {
                sql.append(" AND dialog_id = ?");
                args.add(String.valueOf(dialogId));
            }
            if (!TextUtils.isEmpty(query)) {
                sql.append(" AND (text LIKE ? OR media_desc LIKE ?)");
                String like = "%" + query + "%";
                args.add(like);
                args.add(like);
            }
            sql.append(" ORDER BY event_date DESC, msg_id DESC LIMIT ? OFFSET ?");
            args.add(String.valueOf(limit));
            args.add(String.valueOf(offset));

            try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
                while (c.moveToNext()) {
                    out.add(fromCursor(c));
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> cb.run(out));
        });
    }

    public void deleteSnapshot(Snapshot s, Runnable onDone) {
        if (s == null) {
            return;
        }
        IO_EXEC.execute(() -> {
            try {
                getWritableDatabase().delete(
                    "history_msg",
                    "dialog_id = ? AND kind = ? AND msg_id = ? AND rev = ?",
                    new String[]{
                        String.valueOf(s.dialogId),
                        String.valueOf(s.kind),
                        String.valueOf(s.msgId),
                        String.valueOf(s.rev)
                    }
                );
            } catch (Throwable e) {
                FileLog.e(e);
            }
            if (onDone != null) {
                AndroidUtilities.runOnUIThread(onDone);
            }
        });
    }

    public void clearAll(Runnable onDone) {
        IO_EXEC.execute(() -> {
            try {
                getWritableDatabase().delete("history_msg", null, null);
                editedKeysCache.clear();
            } catch (Throwable e) {
                FileLog.e(e);
            }
            if (onDone != null) {
                AndroidUtilities.runOnUIThread(onDone);
            }
        });
    }

    private synchronized void insertSnapshotSync(Snapshot s, boolean autoNextRev) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            int rev = s.rev;
            if (autoNextRev) {
                try (Cursor c = db.rawQuery(
                        "SELECT COALESCE(MAX(rev), 0) + 1 FROM history_msg WHERE dialog_id = ? AND kind = ? AND msg_id = ?",
                        new String[]{String.valueOf(s.dialogId), String.valueOf(s.kind), String.valueOf(s.msgId)})) {
                    if (c.moveToFirst()) {
                        rev = c.getInt(0);
                    }
                }
            }
            ContentValues cv = new ContentValues();
            cv.put("dialog_id", s.dialogId);
            cv.put("msg_id", s.msgId);
            cv.put("kind", s.kind);
            cv.put("rev", rev);
            cv.put("msg_date", s.msgDate);
            cv.put("event_date", s.eventDate);
            cv.put("from_id", s.fromId);
            cv.put("text", s.text);
            cv.put("media_desc", s.mediaDesc);
            cv.put("reply_to", s.replyTo);
            db.insertWithOnConflict("history_msg", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            writeCounter++;
            if (writeCounter >= 100) {
                writeCounter = 0;
                pruneInternal(db);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private void pruneInternal(SQLiteDatabase db) {
        int days = MokagramSettings.getInt("history.keep_days");
        if (days > 0) {
            long cutoff = (System.currentTimeMillis() / 1000L) - (long) days * 86400L;
            db.delete("history_msg", "event_date < ?", new String[]{String.valueOf(cutoff)});
        }
    }

    private static Snapshot toSnapshot(long dialogId, TLRPC.Message msg, int kind, int rev) {
        Snapshot s = new Snapshot();
        s.dialogId = dialogId;
        s.msgId = msg.id;
        s.kind = kind;
        s.rev = rev;
        s.msgDate = msg.date;
        s.eventDate = (int) (System.currentTimeMillis() / 1000L);
        if (msg.from_id != null) {
            s.fromId = org.telegram.messenger.MessageObject.getPeerId(msg.from_id);
        } else if (dialogId > 0) {
            s.fromId = dialogId;
        }
        s.text = safe(msg.message);
        s.mediaDesc = describeMedia(msg);
        if (msg.reply_to != null) {
            s.replyTo = msg.reply_to.reply_to_msg_id;
        }
        return s;
    }

    private static Snapshot fromCursor(Cursor c) {
        Snapshot s = new Snapshot();
        s.dialogId = c.getLong(0);
        s.msgId = c.getInt(1);
        s.kind = c.getInt(2);
        s.rev = c.getInt(3);
        s.msgDate = c.getInt(4);
        s.eventDate = c.getInt(5);
        s.fromId = c.getLong(6);
        s.text = safe(c.getString(7));
        s.mediaDesc = safe(c.getString(8));
        s.replyTo = c.getInt(9);
        return s;
    }

    public static String describeMedia(TLRPC.Message msg) {
        if (msg == null || msg.media == null || msg.media instanceof TLRPC.TL_messageMediaEmpty) {
            return "";
        }
        if (msg.media instanceof TLRPC.TL_messageMediaPhoto) {
            return "[Photo]";
        }
        if (msg.media instanceof TLRPC.TL_messageMediaDocument && msg.media.document != null) {
            TLRPC.Document doc = msg.media.document;
            String name = FileLoader.getDocumentFileName(doc);
            if (!TextUtils.isEmpty(name)) {
                return "[" + name + "]";
            }
            if (!TextUtils.isEmpty(doc.mime_type)) {
                return "[" + doc.mime_type + "]";
            }
            return "[Media]";
        }
        if (msg.media instanceof TLRPC.TL_messageMediaGeo) {
            return "[Location]";
        }
        if (msg.media instanceof TLRPC.TL_messageMediaContact) {
            return "[Contact]";
        }
        if (msg.media instanceof TLRPC.TL_messageMediaPoll) {
            return "[Poll]";
        }
        if (msg.media instanceof TLRPC.TL_messageMediaWebPage && msg.media.webpage != null) {
            return !TextUtils.isEmpty(msg.media.webpage.url) ? "[" + msg.media.webpage.url + "]" : "[WebPage]";
        }
        return "[Media]";
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
