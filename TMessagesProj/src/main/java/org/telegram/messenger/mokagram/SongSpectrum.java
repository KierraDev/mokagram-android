package org.telegram.messenger.mokagram;

/** Nine logarithmic bands from Android Visualizer packed signed FFT bytes. */
public final class SongSpectrum {
    public static final int BANDS = 9;
    private static final int[] EDGES = { 30, 95, 180, 340, 650, 1250, 2400, 4600, 8700, 16000 };

    private SongSpectrum() {}

    // One bounded timeline shared by the compact and expanded player.
    private static volatile int listeners;
    private static final float[][] history = new float[32][BANDS];
    private static final long[] times = new long[history.length];
    private static int head;
    public static synchronized void listen(boolean on) {
        listeners = Math.max(0, listeners + (on ? 1 : -1));
        if (listeners == 0) java.util.Arrays.fill(times, 0);
    }
    public static boolean wanted() { return listeners > 0; }

    public static synchronized void publish(float[] re, float[] im, int hz, long now) {
        if (hz <= 0 || re.length < 4 || im.length != re.length) return;
        int n = re.length;
        float[] dst = history[head];
        for (int b = 0; b < BANDS; b++) {
            int from = Math.max(1, Math.round(EDGES[b] * (float)n / hz));
            int to = Math.min(n/2, Math.max(from+1, Math.round(EDGES[b+1] * (float)n / hz)));
            float peak = 0;
            for (int k = from; k < to; k++) peak = Math.max(peak, re[k]*re[k]+im[k]*im[k]);
            dst[b] = (float)Math.min(1, Math.log1p(Math.sqrt(peak)*(1 + b*.6)) / 4.7);
        }
        int prev = (head + history.length - 1) % history.length;
        times[head] = Math.min(now + 280, Math.max(now + 110, times[prev] + 1000L*n/hz));
        head = (head + 1) % history.length;
    }

    public static synchronized boolean sample(long now, float[] out) {
        for (int i = 1; i <= times.length; i++) {
            int k = (head + times.length - i) % times.length;
            if (times[k] > now || times[k] == 0) continue;
            if (now - times[k] > 170) break;
            System.arraycopy(history[k],0,out,0,BANDS);
            return true;
        }
        return false;
    }

    public static void read(byte[] fft, int rateMilliHz, float[] levels) {
        if (rateMilliHz <= 0 || fft.length < 4 || levels.length < BANDS) return;
        double scale = 1000.0 * fft.length / rateMilliHz;
        for (int band = 0; band < BANDS; band++) {
            int start = Math.max(1, (int) Math.ceil(EDGES[band] * scale));
            int end = Math.min(fft.length / 2, (int) Math.ceil(EDGES[band + 1] * scale));
            int peak = 0;
            for (int bin = start; bin < end; bin++) {
                int re = fft[2 * bin], im = fft[2 * bin + 1];
                peak = Math.max(peak, re * re + im * im);
            }
            levels[band] = (float) Math.min(1, Math.log1p(peak) * (.115 + .006 * band));
        }
    }
}
