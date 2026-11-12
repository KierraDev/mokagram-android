// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;

import java.io.File;
import java.util.concurrent.Executors;

/**
 * Periodic media cache pruning controlled by misc.autoclean_days (0 = off).
 */
public final class CacheAutoClean {
    private static final long MIN_INTERVAL_MS = 12L * 3600L * 1000L;
    private static volatile boolean scheduled = false;

    private CacheAutoClean() {
    }

    public static void scheduleIfNeeded() {
        if (scheduled) {
            return;
        }
        scheduled = true;
        int days = MokagramSettings.getInt("misc.autoclean_days");
        if (days <= 0) {
            return;
        }
        SharedPreferences prefs = ApplicationLoader.applicationContext.getSharedPreferences("mokagram", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long last = prefs.getLong("misc.last_autoclean_ms", 0L);
        if (now - last < MIN_INTERVAL_MS) {
            return;
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                Thread.sleep(15_000L);
                int currentDays = MokagramSettings.getInt("misc.autoclean_days");
                if (currentDays <= 0) {
                    return;
                }
                long cutoff = System.currentTimeMillis() - currentDays * 24L * 3600L * 1000L;
                int[] dirs = {
                    FileLoader.MEDIA_DIR_CACHE,
                    FileLoader.MEDIA_DIR_IMAGE,
                    FileLoader.MEDIA_DIR_VIDEO,
                    FileLoader.MEDIA_DIR_AUDIO,
                    FileLoader.MEDIA_DIR_DOCUMENT,
                    FileLoader.MEDIA_DIR_STORIES
                };
                for (int dirType : dirs) {
                    File d = FileLoader.getDirectory(dirType);
                    if (d != null && d.isDirectory()) {
                        pruneOld(d, cutoff);
                    }
                }
                prefs.edit().putLong("misc.last_autoclean_ms", System.currentTimeMillis()).apply();
            } catch (Throwable ignore) {
            }
        });
    }

    private static void pruneOld(File dir, long cutoff) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File f : children) {
            if (f.isFile()) {
                if (f.lastModified() > 0 && f.lastModified() < cutoff) {
                    f.delete();
                }
            } else if (f.isDirectory()) {
                pruneOld(f, cutoff);
            }
        }
    }
}
