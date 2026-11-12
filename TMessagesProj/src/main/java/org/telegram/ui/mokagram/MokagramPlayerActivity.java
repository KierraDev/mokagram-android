// This file is part of mokaGram, https://github.com/ecronxy/mokagram-android
// SPDX-License-Identifier: GPL-3.0-or-later
package org.telegram.ui.mokagram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.messenger.mokagram.LrcParser;
import org.telegram.messenger.mokagram.LyricsRepository;
import org.telegram.messenger.mokagram.MokagramSettings;
import org.telegram.messenger.mokagram.SoundCloudClient;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * mokaGram Music Hub: Vinyl spinning cover disc, synchronized LRC lyrics,
 * dynamic cover gradient backdrop, Equalizer/BassBoost presets, queue & SoundCloud streaming.
 */
public class MokagramPlayerActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {
    private static final int TAB_PLAYER = 0;
    private static final int TAB_LYRICS = 1;
    private static final int TAB_QUEUE = 2;
    private static final int TAB_SOUNDCLOUD = 3;

    private FrameLayout rootLayout;
    private View dynamicBgView;
    private VinylCoverView vinylView;
    private ExpressiveSeekView seekView;
    private TextView titleView;
    private TextView artistView;
    private TextView timeLeftView;
    private TextView timeRightView;
    private TextView playPauseBtn;
    private TextView filterBtn;
    private TextView eqBtn;

    private FrameLayout contentPager;
    private LinearLayout playerTabView;
    private ScrollView lyricsScroll;
    private LinearLayout lyricsContainer;
    private ScrollView queueScroll;
    private LinearLayout queueContainer;
    private LinearLayout scTabView;
    private LinearLayout scResultsContainer;
    private EditText scSearchInput;
    private TextView scAuthBtn;

    private final TextView[] tabButtons = new TextView[4];
    private int currentTab = TAB_PLAYER;

    private String lastTrackKey = "";
    private LrcParser.Lyrics currentLyrics = LrcParser.Lyrics.empty();
    private int activeLyricIndex = -1;
    private final List<TextView> lyricViews = new ArrayList<>();

    private MediaPlayer scPlayer;
    private SoundCloudClient.Track scCurrentTrack;
    private boolean scPrepared = false;
    private boolean scPlaying = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateProgressUi();
            handler.postDelayed(this, 180L);
        }
    };

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.messagePlayingDidReset);
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        handler.removeCallbacks(ticker);
        releaseSoundCloudPlayer();
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingProgressDidChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidReset);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (scCurrentTrack == null) {
            refreshTrackMetadata();
            updateProgressUi();
            if (currentTab == TAB_QUEUE) {
                rebuildQueueList();
            }
        }
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(MokaUi.str(context, "MokaMusicHubTitle"));
        actionBar.setBackgroundColor(Color.TRANSPARENT);
        actionBar.setItemsColor(0xffffffff, false);
        actionBar.setTitleColor(0xffffffff);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == 1) {
                    AudioFilterController.showEqualizerDialog(getParentActivity(), resourceProvider, () -> updateFilterLabel(context));
                }
            }
        });
        actionBar.createMenu().addItem(1, R.drawable.msg_settings);

        rootLayout = new FrameLayout(context);
        dynamicBgView = new View(context);
        dynamicBgView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff1f2232, 0xff0d0e14}));
        rootLayout.addView(dynamicBgView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        LinearLayout mainCol = new LinearLayout(context);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setPadding(dp(16), dp(8), dp(16), dp(16));
        rootLayout.addView(mainCol, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        // Tab strip
        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER);
        String[] tabKeys = {"MokaMusicTabPlayer", "MokaMusicTabLyrics", "MokaMusicTabQueue", "SoundCloud"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tv = new TextView(context);
            tv.setText(i == 3 ? "SoundCloud" : MokaUi.str(context, tabKeys[i]));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            tv.setTypeface(AndroidUtilities.bold());
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(12), dp(7), dp(12), dp(7));
            tv.setOnClickListener(v -> selectTab(idx));
            tabButtons[i] = tv;
            tabs.addView(tv, LayoutHelper.createLinear(0, 34, 1f, 3, 0, 3, 0));
        }
        mainCol.addView(tabs, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));

        contentPager = new FrameLayout(context);
        mainCol.addView(contentPager, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        buildPlayerTab(context);
        buildLyricsTab(context);
        buildQueueTab(context);
        buildSoundCloudTab(context);

        contentPager.addView(playerTabView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        contentPager.addView(lyricsScroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        contentPager.addView(queueScroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        contentPager.addView(scTabView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        buildTransportControls(context, mainCol);

        selectTab(TAB_PLAYER);
        refreshTrackMetadata();
        updateProgressUi();
        handler.post(ticker);

        fragmentView = rootLayout;
        return fragmentView;
    }

    private void buildPlayerTab(Context context) {
        playerTabView = new LinearLayout(context);
        playerTabView.setOrientation(LinearLayout.VERTICAL);
        playerTabView.setGravity(Gravity.CENTER);

        vinylView = new VinylCoverView(context);
        vinylView.setOnClickListener(v -> selectTab(TAB_LYRICS));
        playerTabView.addView(vinylView, LayoutHelper.createLinear(230, 230, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 14));

        titleView = new TextView(context);
        titleView.setTextColor(0xffffffff);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setGravity(Gravity.CENTER);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        playerTabView.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 12, 4, 12, 4));

        artistView = new TextView(context);
        artistView.setTextColor(0xb3ffffff);
        artistView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        artistView.setGravity(Gravity.CENTER);
        artistView.setSingleLine(true);
        artistView.setEllipsize(TextUtils.TruncateAt.END);
        playerTabView.addView(artistView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 12, 0, 12, 10));

        LinearLayout dspRow = new LinearLayout(context);
        dspRow.setOrientation(LinearLayout.HORIZONTAL);
        dspRow.setGravity(Gravity.CENTER);
        filterBtn = makeDarkChip(context, "", v -> showFilterPicker(context));
        eqBtn = makeDarkChip(context, "EQ / Bass", v ->
            AudioFilterController.showEqualizerDialog(getParentActivity(), resourceProvider, () -> updateFilterLabel(context)));
        dspRow.addView(filterBtn, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 32, 0, 0, 8, 0));
        dspRow.addView(eqBtn, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 32));
        updateFilterLabel(context);
        playerTabView.addView(dspRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
    }

    private void buildLyricsTab(Context context) {
        lyricsScroll = new ScrollView(context);
        lyricsContainer = new LinearLayout(context);
        lyricsContainer.setOrientation(LinearLayout.VERTICAL);
        lyricsContainer.setPadding(dp(8), dp(12), dp(8), dp(24));
        lyricsScroll.addView(lyricsContainer);
    }

    private void buildQueueTab(Context context) {
        queueScroll = new ScrollView(context);
        queueContainer = new LinearLayout(context);
        queueContainer.setOrientation(LinearLayout.VERTICAL);
        queueScroll.addView(queueContainer);
    }

    private void buildSoundCloudTab(Context context) {
        scTabView = new LinearLayout(context);
        scTabView.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(4), 0, dp(8));

        scSearchInput = new EditText(context);
        scSearchInput.setHint(MokaUi.str(context, "MokaSoundCloudSearchHint"));
        scSearchInput.setHintTextColor(0x88ffffff);
        scSearchInput.setTextColor(0xffffffff);
        scSearchInput.setSingleLine(true);
        scSearchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        scSearchInput.setBackground(MokaUi.roundRect(0x26ffffff, 12));
        scSearchInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        scSearchInput.setOnEditorActionListener((v, actionId, event) -> {
            runSoundCloudSearch(context);
            return true;
        });
        bar.addView(scSearchInput, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 0, 0, 6, 0));

        TextView goBtn = makeDarkChip(context, LocaleController.getString(R.string.Search), v -> runSoundCloudSearch(context));
        bar.addView(goBtn, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 36, 0, 0, 6, 0));

        TextView likesBtn = makeDarkChip(context, "♥", v -> loadSoundCloudLikes(context));
        bar.addView(likesBtn, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 36));
        scTabView.addView(bar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        scAuthBtn = makeDarkChip(context, "", v -> {
            if (SoundCloudClient.isSignedIn()) {
                loadSoundCloudLikes(context);
            } else {
                presentFragment(new SoundCloudLoginActivity(() -> updateScAuthButton(context)));
            }
        });
        updateScAuthButton(context);
        scTabView.addView(scAuthBtn, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 32, Gravity.LEFT, 0, 0, 0, 6));

        ScrollView scScroll = new ScrollView(context);
        scResultsContainer = new LinearLayout(context);
        scResultsContainer.setOrientation(LinearLayout.VERTICAL);
        scScroll.addView(scResultsContainer);
        scTabView.addView(scScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));
    }

    private void buildTransportControls(Context context, LinearLayout mainCol) {
        seekView = new ExpressiveSeekView(context);
        seekView.setListener(fraction -> seekPlayback(fraction));
        mainCol.addView(seekView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 30, 0, 6, 0, 2));

        LinearLayout timeRow = new LinearLayout(context);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeLeftView = new TextView(context);
        timeLeftView.setTextColor(0x99ffffff);
        timeLeftView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        timeRightView = new TextView(context);
        timeRightView.setTextColor(0x99ffffff);
        timeRightView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        timeRightView.setGravity(Gravity.RIGHT);
        timeRow.addView(timeLeftView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        timeRow.addView(timeRightView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        mainCol.addView(timeRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 4, 0, 4, 8));

        LinearLayout controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);

        TextView prevBtn = makeCircleBtn(context, "⏮", 48, 0x22ffffff, v -> {
            if (scCurrentTrack != null) {
                releaseSoundCloudPlayer();
                refreshTrackMetadata();
            } else {
                MediaController.getInstance().playPreviousMessage();
            }
        });
        playPauseBtn = makeCircleBtn(context, "▶", 60, 0xffffffff, v -> togglePlayPause());
        playPauseBtn.setTextColor(0xff111111);
        TextView nextBtn = makeCircleBtn(context, "⏭", 48, 0x22ffffff, v -> {
            if (scCurrentTrack != null) {
                releaseSoundCloudPlayer();
                refreshTrackMetadata();
            } else {
                MediaController.getInstance().playNextMessage();
            }
        });

        controls.addView(prevBtn, LayoutHelper.createLinear(48, 48, 0, 0, 22, 0));
        controls.addView(playPauseBtn, LayoutHelper.createLinear(60, 60));
        controls.addView(nextBtn, LayoutHelper.createLinear(48, 48, 22, 0, 0, 0));
        mainCol.addView(controls, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
    }

    private void selectTab(int idx) {
        currentTab = idx;
        playerTabView.setVisibility(idx == TAB_PLAYER ? View.VISIBLE : View.GONE);
        lyricsScroll.setVisibility(idx == TAB_LYRICS ? View.VISIBLE : View.GONE);
        queueScroll.setVisibility(idx == TAB_QUEUE ? View.VISIBLE : View.GONE);
        scTabView.setVisibility(idx == TAB_SOUNDCLOUD ? View.VISIBLE : View.GONE);

        for (int i = 0; i < 4; i++) {
            boolean active = i == idx;
            tabButtons[i].setTextColor(active ? 0xff111111 : 0xccffffff);
            tabButtons[i].setBackground(MokaUi.roundRect(active ? 0xffffffff : 0x22ffffff, 17));
        }
        if (idx == TAB_QUEUE) {
            rebuildQueueList();
        }
    }

    private void refreshTrackMetadata() {
        Context ctx = getContext();
        String title = "";
        String artist = "";
        String directArtUrl = "";
        Bitmap localCover = null;
        long durationMs = 0;

        if (scCurrentTrack != null) {
            title = scCurrentTrack.title;
            artist = scCurrentTrack.artist;
            directArtUrl = scCurrentTrack.artworkUrl;
            durationMs = scCurrentTrack.durationMs;
        } else {
            MessageObject msg = MediaController.getInstance().getPlayingMessageObject();
            if (msg != null) {
                title = msg.getMusicTitle();
                artist = msg.getMusicAuthor();
                durationMs = Math.max(0L, (long) msg.getDuration() * 1000L);
                AudioInfo info = MediaController.getInstance().getAudioInfo();
                if (info != null) {
                    localCover = info.getCover();
                }
            }
        }

        if (TextUtils.isEmpty(title)) {
            title = ctx != null ? MokaUi.str(ctx, "MokaMusicNothingPlaying") : "Nothing playing";
            artist = "SoundCloud / Telegram";
        }
        titleView.setText(title);
        artistView.setText(artist);

        String trackKey = title + "|" + artist + "|" + durationMs;
        if (trackKey.equals(lastTrackKey)) {
            return;
        }
        lastTrackKey = trackKey;

        if (localCover != null) {
            applyCoverAndPalette(localCover);
        } else {
            applyCoverAndPalette(null);
            final String expectedKey = trackKey;
            MotionCoverController.resolveCover(directArtUrl, title, artist, (bmp, top, bot) -> {
                if (!expectedKey.equals(lastTrackKey) || getParentActivity() == null) return;
                applyCoverAndPalette(bmp);
            });
        }

        activeLyricIndex = -1;
        renderLyricsLoading();
        final String expectedKey = trackKey;
        LyricsRepository.fetch(title, artist, durationMs, lyrics -> {
            if (!expectedKey.equals(lastTrackKey) || getParentActivity() == null) return;
            currentLyrics = lyrics;
            renderLyrics();
        });
    }

    private void applyCoverAndPalette(Bitmap bmp) {
        if (vinylView != null) {
            vinylView.setCover(bmp);
        }
        if (dynamicBgView != null) {
            if (MokagramSettings.get("player.cover_colors", true) && MokagramSettings.get("player.dynamic_background", true) && bmp != null) {
                int[] cols = MotionCoverController.extractColors(bmp);
                dynamicBgView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, cols));
            } else {
                dynamicBgView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff1f2232, 0xff0d0e14}));
            }
        }
    }

    private void updateProgressUi() {
        long posMs = 0;
        long durMs = 0;
        boolean playing = false;

        if (scCurrentTrack != null && scPlayer != null) {
            playing = scPlaying;
            durMs = scPrepared ? Math.max(0, scPlayer.getDuration()) : Math.max(0, scCurrentTrack.durationMs);
            posMs = scPrepared ? Math.max(0, scPlayer.getCurrentPosition()) : 0;
        } else {
            MessageObject msg = MediaController.getInstance().getPlayingMessageObject();
            if (msg != null) {
                playing = !MediaController.getInstance().isMessagePaused();
                durMs = Math.max(0L, (long) msg.getDuration() * 1000L);
                if (msg.audioProgressSec > 0 || msg.audioProgress > 0f) {
                    posMs = msg.audioProgress > 0f && durMs > 0
                        ? Math.round(msg.audioProgress * durMs)
                        : msg.audioProgressSec * 1000L;
                }
            }
        }

        if (vinylView != null) {
            vinylView.setSpinning(playing && MokagramSettings.get("player.vinyl", true));
        }
        float frac = durMs > 0 ? Math.max(0f, Math.min(1f, posMs / (float) durMs)) : 0f;
        if (seekView != null) {
            seekView.updateState(frac, playing && MokagramSettings.get("player.expressive_seek", true));
        }
        if (playPauseBtn != null) {
            playPauseBtn.setText(playing ? "⏸" : "▶");
        }
        if (timeLeftView != null) timeLeftView.setText(formatMs(posMs));
        if (timeRightView != null) timeRightView.setText(formatMs(durMs));

        if (currentLyrics != null && currentLyrics.synced && !currentLyrics.lines.isEmpty()) {
            int nextIdx = LrcParser.findActiveLineIndex(currentLyrics.lines, posMs);
            if (nextIdx != activeLyricIndex) {
                activeLyricIndex = nextIdx;
                highlightActiveLyric();
            }
        }
    }

    private void togglePlayPause() {
        if (scCurrentTrack != null && scPlayer != null && scPrepared) {
            if (scPlayer.isPlaying()) {
                scPlayer.pause();
                scPlaying = false;
            } else {
                scPlayer.start();
                scPlaying = true;
            }
            updateProgressUi();
            return;
        }
        MessageObject msg = MediaController.getInstance().getPlayingMessageObject();
        if (msg == null) return;
        if (MediaController.getInstance().isMessagePaused()) {
            MediaController.getInstance().playMessage(msg);
        } else {
            MediaController.getInstance().pauseMessage(msg);
        }
        updateProgressUi();
    }

    private void seekPlayback(float fraction) {
        if (scCurrentTrack != null && scPlayer != null && scPrepared) {
            int dur = scPlayer.getDuration();
            if (dur > 0) {
                scPlayer.seekTo(Math.round(dur * fraction));
            }
            updateProgressUi();
            return;
        }
        MessageObject msg = MediaController.getInstance().getPlayingMessageObject();
        if (msg != null) {
            MediaController.getInstance().seekToProgress(msg, fraction);
            updateProgressUi();
        }
    }

    private void renderLyricsLoading() {
        if (lyricsContainer == null) return;
        lyricsContainer.removeAllViews();
        lyricViews.clear();
        Context ctx = getContext();
        if (ctx == null) return;
        TextView tv = new TextView(ctx);
        tv.setText(MokaUi.str(ctx, "MokaMusicLyricsLoading"));
        tv.setTextColor(0x99ffffff);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(32), 0, 0);
        lyricsContainer.addView(tv);
    }

    private void renderLyrics() {
        if (lyricsContainer == null) return;
        lyricsContainer.removeAllViews();
        lyricViews.clear();
        Context ctx = getContext();
        if (ctx == null) return;

        if (currentLyrics == null || !currentLyrics.found || currentLyrics.lines.isEmpty()) {
            TextView tv = new TextView(ctx);
            tv.setText(MokaUi.str(ctx, "MokaMusicLyricsEmpty"));
            tv.setTextColor(0x99ffffff);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(32), 0, 0);
            lyricsContainer.addView(tv);
            return;
        }

        for (int i = 0; i < currentLyrics.lines.size(); i++) {
            final LrcParser.Line line = currentLyrics.lines.get(i);
            TextView tv = new TextView(ctx);
            tv.setText(TextUtils.isEmpty(line.text) ? "···" : line.text);
            tv.setTextColor(currentLyrics.synced ? 0x80ffffff : 0xe6ffffff);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
            tv.setPadding(dp(8), dp(8), dp(8), dp(8));
            if (currentLyrics.synced) {
                tv.setOnClickListener(v -> {
                    if (scCurrentTrack != null && scPlayer != null && scPrepared) {
                        scPlayer.seekTo((int) line.timeMs);
                    } else {
                        MessageObject msg = MediaController.getInstance().getPlayingMessageObject();
                        if (msg != null) {
                            MediaController.getInstance().seekToProgressMs(msg, line.timeMs);
                        }
                    }
                    updateProgressUi();
                });
            }
            lyricViews.add(tv);
            lyricsContainer.addView(tv);
        }
        highlightActiveLyric();
    }

    private void highlightActiveLyric() {
        for (int i = 0; i < lyricViews.size(); i++) {
            TextView tv = lyricViews.get(i);
            boolean active = i == activeLyricIndex;
            tv.setTextColor(active ? 0xffffffff : 0x77ffffff);
            tv.setTypeface(active ? AndroidUtilities.bold() : AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_REGULAR));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, active ? 20 : 17);
            if (active && currentTab == TAB_LYRICS && lyricsScroll != null) {
                int targetY = Math.max(0, tv.getTop() - lyricsScroll.getHeight() / 3);
                lyricsScroll.smoothScrollTo(0, targetY);
            }
        }
    }

    private void rebuildQueueList() {
        if (queueContainer == null) return;
        queueContainer.removeAllViews();
        Context ctx = getContext();
        if (ctx == null) return;
        List<MessageObject> list = MediaController.getInstance().getPlaylist();
        MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        if (list == null || list.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText(MokaUi.str(ctx, "MokaMusicQueueEmpty"));
            empty.setTextColor(0x99ffffff);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(32), 0, 0);
            queueContainer.addView(empty);
            return;
        }
        for (MessageObject item : list) {
            boolean current = playing != null && item.getId() == playing.getId() && scCurrentTrack == null;
            LinearLayout row = makeTrackRow(ctx, item.getMusicTitle(), item.getMusicAuthor(), formatMs(item.getDuration() * 1000L), current, v -> {
                releaseSoundCloudPlayer();
                MediaController.getInstance().playMessage(item);
                selectTab(TAB_PLAYER);
            });
            queueContainer.addView(row);
        }
    }

    private void runSoundCloudSearch(Context context) {
        String q = scSearchInput.getText() == null ? "" : scSearchInput.getText().toString().trim();
        scResultsContainer.removeAllViews();
        TextView loading = new TextView(context);
        loading.setText(LocaleController.getString(R.string.Loading));
        loading.setTextColor(0x99ffffff);
        loading.setPadding(dp(8), dp(16), dp(8), dp(8));
        scResultsContainer.addView(loading);
        SoundCloudClient.searchTracks(q, (tracks, err) -> {
            if (getParentActivity() == null) return;
            renderSoundCloudTracks(context, tracks, err);
        });
    }

    private void loadSoundCloudLikes(Context context) {
        if (!SoundCloudClient.isSignedIn()) {
            presentFragment(new SoundCloudLoginActivity(() -> loadSoundCloudLikes(context)));
            return;
        }
        scResultsContainer.removeAllViews();
        TextView loading = new TextView(context);
        loading.setText(LocaleController.getString(R.string.Loading));
        loading.setTextColor(0x99ffffff);
        loading.setPadding(dp(8), dp(16), dp(8), dp(8));
        scResultsContainer.addView(loading);
        SoundCloudClient.loadMyLikes((tracks, err) -> {
            if (getParentActivity() == null) return;
            renderSoundCloudTracks(context, tracks, err);
        });
    }

    private void renderSoundCloudTracks(Context context, List<SoundCloudClient.Track> tracks, String err) {
        scResultsContainer.removeAllViews();
        if (err != null) {
            TextView tv = new TextView(context);
            tv.setText(err);
            tv.setTextColor(0xffff8a80);
            tv.setPadding(dp(8), dp(16), dp(8), dp(8));
            scResultsContainer.addView(tv);
            return;
        }
        if (tracks == null || tracks.isEmpty()) {
            TextView tv = new TextView(context);
            tv.setText(MokaUi.str(context, "MokaSearchNoResults"));
            tv.setTextColor(0x99ffffff);
            tv.setPadding(dp(8), dp(16), dp(8), dp(8));
            scResultsContainer.addView(tv);
            return;
        }
        for (SoundCloudClient.Track track : tracks) {
            boolean active = scCurrentTrack != null && track.id.equals(scCurrentTrack.id);
            scResultsContainer.addView(makeTrackRow(context, track.title, track.artist, formatMs(track.durationMs), active, v -> {
                playSoundCloudTrack(track);
                selectTab(TAB_PLAYER);
            }));
        }
    }

    private void playSoundCloudTrack(SoundCloudClient.Track track) {
        MessageObject tgMsg = MediaController.getInstance().getPlayingMessageObject();
        if (tgMsg != null && !MediaController.getInstance().isMessagePaused()) {
            MediaController.getInstance().pauseMessage(tgMsg);
        }
        scCurrentTrack = track;
        lastTrackKey = "";
        refreshTrackMetadata();
        SoundCloudClient.resolveStreamUrl(track, (streamUrl, err) -> {
            if (getParentActivity() == null || err != null || TextUtils.isEmpty(streamUrl)) return;
            startSoundCloudMediaPlayer(streamUrl);
        });
    }

    private void startSoundCloudMediaPlayer(String streamUrl) {
        releaseSoundCloudStreamOnly();
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build());
            mp.setDataSource(streamUrl);
            mp.setOnPreparedListener(player -> {
                if (scPlayer != player) return;
                scPrepared = true;
                scPlaying = true;
                player.start();
                AudioFilterController.attachToSession(player.getAudioSessionId());
                updateProgressUi();
            });
            mp.setOnCompletionListener(player -> {
                scPlaying = false;
                updateProgressUi();
            });
            mp.prepareAsync();
            scPlayer = mp;
        } catch (Exception ignored) {
        }
    }

    private void releaseSoundCloudPlayer() {
        releaseSoundCloudStreamOnly();
        scCurrentTrack = null;
        lastTrackKey = "";
    }

    private void releaseSoundCloudStreamOnly() {
        scPrepared = false;
        scPlaying = false;
        if (scPlayer != null) {
            try {
                scPlayer.stop();
            } catch (Throwable ignored) {
            }
            try {
                scPlayer.release();
            } catch (Throwable ignored) {
            }
            scPlayer = null;
        }
    }

    private void showFilterPicker(Context ctx) {
        CharSequence[] items = new CharSequence[AudioFilterController.FILTER_CHOICE_RES.length];
        for (int i = 0; i < items.length; i++) {
            items[i] = MokaUi.str(ctx, AudioFilterController.FILTER_CHOICE_RES[i]);
        }
        new AlertDialog.Builder(ctx, resourceProvider)
            .setTitle(MokaUi.str(ctx, "MokaAudioFilter"))
            .setItems(items, (d, which) -> {
                MokagramSettings.setInt("player.audio_filter", which);
                AudioFilterController.onSettingChanged();
                updateFilterLabel(ctx);
            })
            .show();
    }

    private void updateFilterLabel(Context ctx) {
        if (filterBtn == null || ctx == null) return;
        int idx = Math.max(0, Math.min(AudioFilterController.FILTER_CHOICE_RES.length - 1, MokagramSettings.getInt("player.audio_filter")));
        filterBtn.setText("🎙 " + MokaUi.str(ctx, AudioFilterController.FILTER_CHOICE_RES[idx]));
    }

    private void updateScAuthButton(Context ctx) {
        if (scAuthBtn == null || ctx == null) return;
        if (SoundCloudClient.isSignedIn()) {
            scAuthBtn.setText("☁️ " + SoundCloudClient.getUsername());
        } else {
            scAuthBtn.setText("☁️ " + MokaUi.str(ctx, "MokaSoundCloudLogin"));
        }
    }

    private LinearLayout makeTrackRow(Context ctx, String title, String artist, String dur, boolean active, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(MokaUi.roundRect(active ? 0x33ffffff : 0x12ffffff, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        row.setLayoutParams(lp);
        row.setOnClickListener(click);

        TextView t = new TextView(ctx);
        t.setText(TextUtils.isEmpty(title) ? "Unknown track" : title);
        t.setTextColor(0xffffffff);
        t.setTypeface(active ? AndroidUtilities.bold() : AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_REGULAR));
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t);

        TextView sub = new TextView(ctx);
        sub.setText((TextUtils.isEmpty(artist) ? "" : artist + "  •  ") + dur);
        sub.setTextColor(0x99ffffff);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        sub.setSingleLine(true);
        row.addView(sub);
        return row;
    }

    private static TextView makeDarkChip(Context ctx, String text, View.OnClickListener onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(0xffffffff);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        tv.setTypeface(AndroidUtilities.bold());
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(6), dp(12), dp(6));
        tv.setBackground(MokaUi.roundRect(0x28ffffff, 16));
        tv.setOnClickListener(onClick);
        return tv;
    }

    private static TextView makeCircleBtn(Context ctx, String label, int sizeDp, int bgColor, View.OnClickListener onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(0xffffffff);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp > 52 ? 22 : 18);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(bgColor);
        tv.setBackground(gd);
        tv.setOnClickListener(onClick);
        return tv;
    }

    private static String formatMs(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        return String.format(Locale.US, "%d:%02d", sec / 60L, sec % 60L);
    }

    private static final class VinylCoverView extends View {
        private Bitmap cover;
        private BitmapShader coverShader;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint groovePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix shaderMatrix = new Matrix();
        private float angleDeg = 0f;
        private boolean spinning = false;
        private long lastTickMs = 0L;

        VinylCoverView(Context ctx) {
            super(ctx);
            groovePaint.setStyle(Paint.Style.STROKE);
            groovePaint.setStrokeWidth(dp(1));
        }

        void setCover(Bitmap bmp) {
            cover = bmp;
            coverShader = bmp != null ? new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) : null;
            invalidate();
        }

        void setSpinning(boolean s) {
            if (spinning == s) return;
            spinning = s;
            lastTickMs = SystemClock.uptimeMillis();
            if (spinning) invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            float r = Math.min(w, h) * 0.48f;
            float cx = w / 2f;
            float cy = h / 2f;

            if (spinning) {
                long now = SystemClock.uptimeMillis();
                float dt = Math.min(100L, Math.max(0L, now - lastTickMs)) / 1000f;
                lastTickMs = now;
                angleDeg = (angleDeg + dt * 28f) % 360f;
                postInvalidateOnAnimation();
            }

            canvas.save();
            canvas.rotate(angleDeg, cx, cy);

            // Outer vinyl disc
            paint.setShader(new RadialGradient(cx, cy, r, new int[]{0xff28282c, 0xff141418, 0xff09090b}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, paint);
            paint.setShader(null);

            for (float gr = r * 0.94f; gr > r * 0.62f; gr -= dp(5)) {
                groovePaint.setColor(0x22ffffff);
                canvas.drawCircle(cx, cy, gr, groovePaint);
            }

            // Center label artwork
            float artR = r * 0.60f;
            if (coverShader != null && cover != null && !cover.isRecycled()) {
                float s = (artR * 2f) / Math.min(cover.getWidth(), cover.getHeight());
                shaderMatrix.reset();
                shaderMatrix.postScale(s, s);
                shaderMatrix.postTranslate(cx - (cover.getWidth() * s) / 2f, cy - (cover.getHeight() * s) / 2f);
                coverShader.setLocalMatrix(shaderMatrix);
                paint.setShader(coverShader);
                canvas.drawCircle(cx, cy, artR, paint);
                paint.setShader(null);
            } else {
                paint.setColor(0xff3b3e54);
                canvas.drawCircle(cx, cy, artR, paint);
            }

            // Center spindle hole
            paint.setColor(0xff101116);
            canvas.drawCircle(cx, cy, dp(8), paint);
            groovePaint.setColor(0x55ffffff);
            canvas.drawCircle(cx, cy, dp(8), groovePaint);

            canvas.restore();
        }
    }

    private static final class ExpressiveSeekView extends View {
        interface OnSeekListener {
            void onSeek(float fraction);
        }

        private float progress = 0f;
        private boolean wavy = false;
        private float phase = 0f;
        private OnSeekListener listener;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wavePath = new Path();

        ExpressiveSeekView(Context ctx) {
            super(ctx);
            trackPaint.setColor(0x38ffffff);
            trackPaint.setStrokeWidth(dp(3));
            trackPaint.setStrokeCap(Paint.Cap.ROUND);
            activePaint.setColor(0xffffffff);
            activePaint.setStyle(Paint.Style.STROKE);
            activePaint.setStrokeWidth(dp(3));
            activePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setListener(OnSeekListener l) {
            listener = l;
        }

        void updateState(float p, boolean useWave) {
            progress = Math.max(0f, Math.min(1f, p));
            wavy = useWave;
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
                float frac = Math.max(0f, Math.min(1f, event.getX() / Math.max(1f, getWidth())));
                progress = frac;
                invalidate();
                if (action == MotionEvent.ACTION_UP && listener != null) {
                    listener.onSeek(frac);
                }
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cy = getHeight() / 2f;
            float left = dp(6);
            float right = getWidth() - dp(6);
            float len = Math.max(1f, right - left);
            float thumbX = left + len * progress;

            canvas.drawLine(thumbX, cy, right, cy, trackPaint);

            if (wavy) {
                phase = (phase + 0.16f) % 6.283f;
                wavePath.rewind();
                wavePath.moveTo(left, cy);
                float amp = dp(3);
                for (float x = left; x <= thumbX; x += dp(3)) {
                    float y = cy + (float) Math.sin((x - left) * 0.08f - phase) * amp;
                    wavePath.lineTo(x, y);
                }
                canvas.drawPath(wavePath, activePaint);
                postInvalidateOnAnimation();
            } else {
                canvas.drawLine(left, cy, thumbX, cy, activePaint);
            }

            activePaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(thumbX, cy, dp(6), activePaint);
            activePaint.setStyle(Paint.Style.STROKE);
        }
    }
}