// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java LRC lyrics parser and title cleaner matching Desktop mokagram_lyrics.cpp.
 */
public final class LrcParser {
    public static final class Line {
        public final long timeMs;
        public final String text;

        public Line(long timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text;
        }
    }

    public static final class Lyrics {
        public final List<Line> lines;
        public final boolean synced;
        public final boolean found;
        public final boolean unavailable;

        public Lyrics(List<Line> lines, boolean synced, boolean found, boolean unavailable) {
            this.lines = Collections.unmodifiableList(lines);
            this.synced = synced;
            this.found = found;
            this.unavailable = unavailable;
        }

        public static Lyrics empty() {
            return new Lyrics(Collections.emptyList(), false, false, false);
        }

        public static Lyrics unavailable() {
            return new Lyrics(Collections.emptyList(), false, false, true);
        }
    }

    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\]");
    private static final Pattern BRACKETS = Pattern.compile("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]");
    private static final Pattern ANY_TAG = Pattern.compile("\\[[^\\]]*\\]");

    private LrcParser() {
    }

    public static Lyrics parseLrc(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Lyrics.empty();
        }
        List<Line> out = new ArrayList<>();
        String[] rawLines = text.split("\\r?\\n");
        for (String raw : rawLines) {
            List<Long> times = new ArrayList<>();
            int lastEnd = 0;
            Matcher m = STAMP.matcher(raw);
            while (m.find()) {
                long mins = Long.parseLong(m.group(1));
                long secs = Long.parseLong(m.group(2));
                String frac = m.group(3);
                long ms = 0;
                if (frac != null && !frac.isEmpty()) {
                    while (frac.length() < 3) {
                        frac = frac + "0";
                    }
                    ms = Long.parseLong(frac.substring(0, 3));
                }
                times.add(mins * 60000L + secs * 1000L + ms);
                lastEnd = m.end();
            }
            if (times.isEmpty()) {
                continue;
            }
            String lyric = raw.substring(lastEnd).trim();
            for (long t : times) {
                out.add(new Line(t, lyric));
            }
        }
        Collections.sort(out, Comparator.comparingLong(a -> a.timeMs));
        boolean hasLines = !out.isEmpty();
        return new Lyrics(out, hasLines, hasLines, false);
    }

    public static Lyrics scaleTimes(Lyrics lyrics, double ratio) {
        if (lyrics == null || !lyrics.synced || Math.abs(ratio - 1.0) < 0.01) {
            return lyrics;
        }
        List<Line> scaled = new ArrayList<>(lyrics.lines.size());
        for (Line line : lyrics.lines) {
            scaled.add(new Line(Math.round(line.timeMs * ratio), line.text));
        }
        return new Lyrics(scaled, true, lyrics.found, lyrics.unavailable);
    }

    public static Lyrics parsePlain(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Lyrics.empty();
        }
        String stripped = ANY_TAG.matcher(text).replaceAll("");
        List<Line> out = new ArrayList<>();
        for (String raw : stripped.split("\\r?\\n")) {
            out.add(new Line(0L, raw.trim()));
        }
        boolean hasAny = false;
        for (Line l : out) {
            if (!l.text.isEmpty()) {
                hasAny = true;
                break;
            }
        }
        return hasAny ? new Lyrics(out, false, true, false) : Lyrics.empty();
    }

    public static String withoutBrackets(String text) {
        if (text == null) {
            return "";
        }
        String cleaned = BRACKETS.matcher(text).replaceAll("").trim();
        return cleaned.isEmpty() ? text.trim() : cleaned;
    }

    public static String cleanTitle(String title, String artist) {
        String t = title == null ? "" : title.trim();
        String a = artist == null ? "" : artist.trim();
        if (!a.isEmpty() && t.toLowerCase(Locale.ROOT).startsWith(a.toLowerCase(Locale.ROOT) + " - ")) {
            t = t.substring(a.length() + 3).trim();
        }
        return t;
    }

    public static int findActiveLineIndex(List<Line> lines, long posMs) {
        if (lines == null || lines.isEmpty()) {
            return -1;
        }
        long target = Math.max(0L, posMs + 150L);
        int active = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs <= target) {
                active = i;
            } else {
                break;
            }
        }
        return active;
    }
}
