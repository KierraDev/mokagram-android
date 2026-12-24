// This file is part of mokaGram. SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.messenger.mokagram;

import java.io.InputStream;
import java.io.IOException;
import java.net.URL;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.AndroidUtilities;
import org.json.JSONObject;

public final class MokaPluginCatalog {
    private static final String BASE = "https://raw.githubusercontent.com/ecronxy/mokagram-plugins/main/";

    public static final class Entry {
        public final String id, version;
        private final String hash;
        private final int length;

        private Entry(String id, String version, int length, String hash) {
            this.id = id;
            this.version = version;
            this.hash = hash;
            this.length = length;
        }

        public void fetch(java.util.function.Consumer<JSONObject> done) {
            Utilities.globalQueue.postRunnable(() -> {
                HttpsURLConnection http = null;
                try {
                    http = (HttpsURLConnection) new URL(BASE + id + ".plugin").openConnection();
                    http.setInstanceFollowRedirects(false);
                    http.setConnectTimeout(8000);
                    http.setReadTimeout(10000);
                    if (http.getResponseCode() != 200) throw new IOException();
                    byte[] data = new byte[length];
                    try (InputStream stream = http.getInputStream()) {
                        int offset = 0;
                        while (offset < length) {
                            int n = stream.read(data, offset, length - offset);
                            if (n <= 0) throw new IOException();
                            offset += n;
                        }
                        if (stream.read() != -1) throw new IOException();
                    }
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
                    for (int i = 0; i < digest.length; i++) {
                        if ((digest[i] & 255) != Integer.parseInt(hash.substring(i * 2, i * 2 + 2), 16)) throw new IOException();
                    }
                    MokaPlugins.inspect(new String(data, StandardCharsets.UTF_8), done);
                } catch (Exception problem) {
                    AndroidUtilities.runOnUIThread(() -> done.accept(null));
                } finally {
                    if (http != null) http.disconnect();
                }
            });
        }
    }

    // Snapshot of the signed desktop catalog. New versions require compatibility review.
    public static final Entry[] ENTRIES = {
        new Entry("quick_phrases", "1.0.0", 1237, "b18ad55a549decc59deb67786c417c2c91fc1d70ae23bd77b524524258936e72"),
        new Entry("random_picker", "1.0.0", 1527, "105d8e708da9f767eb4048dae76ad7d483fe0e6025965be8317b52639bb82b49"),
        new Entry("text_tools", "1.0.0", 1418, "379b4de10e5e8615761ee351fd5423583b8a25a5fa04a923cee395a6bdd98e99"),
    };
}
