package org.telegram.ui.mokagram;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.mokagram.SongSpectrum;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Passive in-app meter. Never attach to the global mix or request a permission. */
public final class MokaSongMeter extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix transform = new Matrix();
    private final float[] target = new float[SongSpectrum.BANDS];
    private final float[] level = new float[SongSpectrum.BANDS];
    private long lastFrame;
    private boolean running, listening;

    public MokaSongMeter(Context context) {
        super(context);
        surface.setColor(0xff151517);
    }

    private MokaMusicIsland island;
    private Runnable openHub;

    public void setOpenHub(Runnable action) {
        openHub = action;
        setOnClickListener(v -> {
            if (island != null || !isShown() || !isAttachedToWindow()) return;
            island = new MokaMusicIsland(this, openHub, () -> island = null);
            island.show();
        });
        setOnLongClickListener(v -> {
            if (island == null) openHub.run();
            return true;
        });
    }

    private void closeIsland() {
        if (island != null) island.close();
    }

    public void setPlaying(boolean active) {
        if (active != running) {
            running = active;
            invalidate();
        }
        sync();
        if (island != null) island.refresh();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sync();
    }

    @Override protected void onDetachedFromWindow() {
        closeIsland();
        stop();
        super.onDetachedFromWindow();
    }

    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility != VISIBLE) closeIsland();
        sync();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) closeIsland();
        sync();
    }

    private void sync() {
        boolean enabled = running && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE
                && (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled());
        if (!enabled) stop();
        else if (!listening) {
            SongSpectrum.listen(true);
            listening = true;
            postInvalidateOnAnimation();
        }
    }

    private void stop() {
        if (!listening) return;
        SongSpectrum.listen(false);
        listening = false;
        java.util.Arrays.fill(level, 0f);
        java.util.Arrays.fill(target, 0f);
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w > 0) ink.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{0xffffa167, 0xffffe2bf, 0xfffafafa, 0xffff8c6b},
                null, Shader.TileMode.MIRROR));
    }

    // Mirror the same smoothed levels without opening a second audio effect.
    void drawLevels(Canvas canvas, int width, int height) {
        if (getWidth() <= 0) return;
        canvas.save();
        canvas.scale(width / (float) getWidth(), 1);
        float step = (getWidth() - dp(12)) / (float) level.length;
        float half = step * .32f;
        for (int i = 0; i < level.length; i++) {
            float x = dp(6) + (i + .5f) * step;
            float y = dp(1.5f) + dp(8) * level[i];
            if (!running) y = dp(1.5f) + dp(1.2f) * (i % 3);
            canvas.drawRoundRect(x - half, height * .5f - y, x + half, height * .5f + y, half, half, ink);
        }
        canvas.restore();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), cy = getHeight() * .5f;
        float radius = Math.min(cy, dp(12));
        canvas.drawRoundRect(0, cy - radius, w, cy + radius, radius, radius, surface);
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(80, now - lastFrame);
        lastFrame = now;
        boolean fresh = listening && SongSpectrum.sample(now, target);
        if (fresh && ink.getShader() != null) {
            transform.setTranslate(w * .55f * (float) Math.sin(now * .0016), 0);
            ink.getShader().setLocalMatrix(transform);
        }
        boolean moving = false;
        for (int i = 0; i < level.length; i++) {
            float goal = fresh ? target[i] : 0;
            float diff = goal - level[i];
            level[i] += diff * (1f - (float) Math.exp(-dt / (diff > 0 ? 32f : 125f)));
            moving |= Math.abs(diff) > .015f;
        }
        drawLevels(canvas, getWidth(), getHeight());
        if (island != null) island.redrawMeter();
        if (moving || fresh) postInvalidateOnAnimation();
        else if (listening) postInvalidateDelayed(48);
    }
}
