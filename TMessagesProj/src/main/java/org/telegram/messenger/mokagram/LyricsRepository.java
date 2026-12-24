// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import android.net.Uri;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fetches synchronized LRC and plain lyrics from lrclib.net with in-memory LRU caching.
 */
public final class LyricsRepository {
    public interface Callback {
        void onResult(LrcParser.Lyrics lyrics);
    }

    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final ExecutorService EXEC = Executors.newCachedThreadPool();
    private static final Map<String, LrcParser.Lyrics> CACHE = new LinkedHashMap<String, LrcParser.Lyrics>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, LrcParser.Lyrics> eldest) {
            return size() > 64;
        }
    };

    private LyricsRepository() {
    }

    public static void fetch(String title, String artist, long durationMs, Callback cb) {
        if (!MokagramSettings.get("lyrics.enabled", true)) {
            post(cb, LrcParser.Lyrics.empty());
            return;
        }
        final String cleanTitle = LrcParser.cleanTitle(title, artist);
        final String cleanArtist = artist == null ? "" : artist.trim();
        if (TextUtils.isEmpty(cleanTitle)) {
            post(cb, LrcParser.Lyrics.empty());
            return;
        }
        final String cacheKey = cleanTitle + "\n" + cleanArtist + "\n" + durationMs;
        synchronized (CACHE) {
            LrcParser.Lyrics cached = CACHE.get(cacheKey);
            if (cached != null) {
                post(cb, cached);
                return;
            }
        }
        EXEC.execute(() -> {
            LrcParser.Lyrics res = queryLrclib(cleanTitle, cleanArtist, durationMs);
            if (!res.found) {
                String simplifiedTitle = LrcParser.withoutBrackets(cleanTitle);
                if (!simplifiedTitle.equals(cleanTitle)) {
                    res = queryLrclib(simplifiedTitle, cleanArtist, durationMs);
                }
            }
            if (!res.found && !TextUtils.isEmpty(cleanArtist)) {
                res = queryLrclib(cleanTitle, "", durationMs);
            }
            if (!res.unavailable) {
                synchronized (CACHE) {
                    CACHE.put(cacheKey, res);
                }
            }
            post(cb, res);
        });
    }

    private static LrcParser.Lyrics queryLrclib(String trackName, String artistName, long durationMs) {
        try {
            StringBuilder url = new StringBuilder("https://lrclib.net/api/search?track_name=")
                .append(encode(trackName));
            if (!TextUtils.isEmpty(artistName)) {
                url.append("&artist_name=").append(encode(artistName));
            }
            String body = httpGet(url.toString());
            if (body == null) {
                return LrcParser.Lyrics.unavailable();
            }
            JSONArray arr = new JSONArray(body);
            return pickBest(arr, durationMs);
        } catch (Exception ignored) {
            return LrcParser.Lyrics.unavailable();
        }
    }

    private static LrcParser.Lyrics pickBest(JSONArray list, long durationMs) {
        JSONObject best = null;
        double bestScore = -1e9;
        boolean bestSynced = false;
        double bestRatio = 1.0;

        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            if (item == null) continue;
            String synced = item.optString("syncedLyrics", "");
            String plain = item.optString("plainLyrics", "");
            if (TextUtils.isEmpty(synced) && TextUtils.isEmpty(plain)) continue;

            double sourceMs = item.optDouble("duration", 0.0) * 1000.0;
            double ratio = (durationMs > 0 && sourceMs > 0.0) ? (durationMs / sourceMs) : 1.0;
            double diff = (durationMs > 0 && sourceMs > 0.0) ? Math.abs(sourceMs - durationMs) : 0.0;

            boolean useSynced = false;
            double score = 10.0 - Math.min(diff / 1000.0, 9.0);
            if (!TextUtils.isEmpty(synced) && (durationMs <= 0 || diff <= 12000.0)) {
                useSynced = true;
                score = 100.0 - diff / 1000.0;
            } else if (!TextUtils.isEmpty(synced) && ratio > 0.5 && ratio < 2.0) {
                useSynced = true;
                score = 60.0 - Math.abs(Math.log(ratio)) * 20.0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = item;
                bestSynced = useSynced;
                bestRatio = ratio;
            }
        }
        if (best == null) {
            return LrcParser.Lyrics.empty();
        }
        if (bestSynced) {
            LrcParser.Lyrics lrc = LrcParser.parseLrc(best.optString("syncedLyrics", ""));
            if (lrc.found) {
                return LrcParser.scaleTimes(lrc, bestRatio);
            }
        }
        String plain = best.optString("plainLyrics", "");
        if (!TextUtils.isEmpty(plain)) {
            return LrcParser.parsePlain(plain);
        }
        return LrcParser.parsePlain(best.optString("syncedLyrics", ""));
    }

    private static String httpGet(String rawUrl) {
        HttpURLConnection conn = null;
        try {
            Uri uri = Uri.parse(rawUrl);
            if (!"https".equals(uri.getScheme()) || !"lrclib.net".equals(uri.getHost())) {
                return null;
            }
            conn = (HttpURLConnection) new URL(rawUrl).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "mokaGram/1.1 (https://github.com/ecronxy/mokagram-android)");
            if (conn.getResponseCode() != 200) {
                return null;
            }
            try (InputStream in = conn.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int total = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_BYTES) return null;
                    out.write(buf, 0, n);
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception ignored) {
            return s;
        }
    }

    private static void post(Callback cb, LrcParser.Lyrics res) {
        if (cb != null) {
            AndroidUtilities.runOnUIThread(() -> cb.onResult(res));
        }
    }
}
