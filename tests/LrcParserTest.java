// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
import org.telegram.messenger.mokagram.LrcParser;

public class LrcParserTest {
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        String lrc = "[00:12.34]First line\n[00:15.0][00:25.5]Chorus\n[00:05.100]Intro";
        LrcParser.Lyrics parsed = LrcParser.parseLrc(lrc);
        check(parsed.found && parsed.synced, "Should parse synced LRC");
        check(parsed.lines.size() == 4, "Should expand dual timestamps");
        check(parsed.lines.get(0).timeMs == 5100L && "Intro".equals(parsed.lines.get(0).text), "Should sort timestamps");
        check(parsed.lines.get(1).timeMs == 12340L, "Should convert 2-digit centiseconds");
        check(parsed.lines.get(3).timeMs == 25500L && "Chorus".equals(parsed.lines.get(3).text), "Should duplicate Chorus at 25.5s");

        check(LrcParser.findActiveLineIndex(parsed.lines, 4000L) == -1, "Before first line");
        check(LrcParser.findActiveLineIndex(parsed.lines, 5000L) == 0, "With 150ms lookahead");
        check(LrcParser.findActiveLineIndex(parsed.lines, 20000L) == 2, "At 20s active is 15s chorus");

        LrcParser.Lyrics scaled = LrcParser.scaleTimes(parsed, 1.2);
        check(scaled.lines.get(0).timeMs == 6120L, "Should scale timestamps by ratio");

        LrcParser.Lyrics plain = LrcParser.parsePlain("Line A\n[00:10]Line B");
        check(plain.found && !plain.synced, "Plain lyrics fallback");
        check("Line B".equals(plain.lines.get(1).text), "Plain lyrics strip LRC tags");

        check("Nightcall".equals(LrcParser.withoutBrackets("Nightcall (slowed + reverb)")), "Strip brackets");
        check("Numb".equals(LrcParser.cleanTitle("Linkin Park - Numb", "Linkin Park")), "Clean artist prefix");

        System.out.println("LrcParserTest passed");
    }
}