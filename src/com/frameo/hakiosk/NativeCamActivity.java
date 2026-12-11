package com.frameo.hakiosk;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * Native Frigate camera viewer: RTSP streams from Frigate's go2rtc RTSP
 * restream port (8554) decoded by Android MediaPlayer straight to
 * SurfaceViews, bypassing the WebView entirely. Used when cam_mode=native.
 * Long-press opens settings; Back returns (MainActivity then exits or
 * resumes the dashboard depending on the current cam_mode).
 */
public class NativeCamActivity extends Activity {
    public static volatile NativeCamActivity instance;

    private static final String TAG = "HaKioskNativeCam";

    private SharedPreferences prefs;
    private final Handler handler = new Handler();
    private float appliedBrightness = -1f;
    private long lastTouchUptime = 0;
    private boolean longPressFired = false;

    private View overlayView;
    private MediaPlayer[] players;
    private SurfaceHolder[] holders;
    private String[][] candidates;
    private int[] candidateIndex;
    private boolean[] retryScheduled;

    private final Runnable dimCheckRunnable = new Runnable() {
        @Override public void run() {
            evaluateDim();
            handler.postDelayed(this, 30000);
        }
    };
    private final Runnable redimRunnable = new Runnable() {
        @Override public void run() {
            evaluateDim();
        }
    };
    private final Runnable longPressRunnable = new Runnable() {
        @Override public void run() {
            if (!longPressFired) {
                longPressFired = true;
                openSettings();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        instance = this;
        prefs = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        buildLayout();
        handler.post(dimCheckRunnable);
        evaluateDim();
    }

    private String frigateHost() {
        String f = prefs.getString(SettingsActivity.KEY_FRIGATE_URL, "").trim();
        int scheme = f.indexOf("://");
        if (scheme >= 0) f = f.substring(scheme + 3);
        int slash = f.indexOf('/');
        if (slash >= 0) f = f.substring(0, slash);
        int colon = f.indexOf(':');
        if (colon >= 0) f = f.substring(0, colon);
        return f.trim();
    }

    private void buildLayout() {
        String host = frigateHost();
        String[] cams = prefs.getString(SettingsActivity.KEY_CAMERAS, "")
                .split(",");
        java.util.List<String> names = new java.util.ArrayList<String>();
        for (String c : cams) {
            String t = c.trim();
            if (!t.isEmpty()) names.add(t);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        if (host.isEmpty() || names.isEmpty()) {
            TextView msg = new TextView(this);
            msg.setText("Set the Frigate URL and cameras in HA Kiosk settings, then reopen.");
            msg.setTextColor(Color.WHITE);
            msg.setTextSize(20);
            msg.setGravity(Gravity.CENTER);
            msg.setPadding(48, 48, 48, 48);
            root.addView(msg, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            showContent(root);
            players = new MediaPlayer[0];
            holders = new SurfaceHolder[0];
            candidates = new String[0][];
            candidateIndex = new int[0];
            retryScheduled = new boolean[0];
            return;
        }

        int n = names.size();
        players = new MediaPlayer[n];
        holders = new SurfaceHolder[n];
        candidates = new String[n][];
        candidateIndex = new int[n];
        retryScheduled = new boolean[n];
        for (int i = 0; i < n; i++) {
            String cam = names.get(i);
            if ("birdseye".equals(cam)) {
                candidates[i] = new String[]{"birdseye"};
            } else {
                candidates[i] = new String[]{cam + "_sub", cam};
            }
        }

        int cols = Math.min(n, 3);
        int rows = (n + cols - 1) / cols;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            for (int c = 0; c < cols; c++) {
                final int idx = r * cols + c;
                FrameLayout tile = new FrameLayout(this);
                tile.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1f));
                tile.setBackgroundColor(Color.BLACK);
                if (idx < n) {
                    final SurfaceView sv = new SurfaceView(this);
                    sv.setLayoutParams(new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                    tile.addView(sv);
                    TextView label = new TextView(this);
                    label.setText(names.get(idx));
                    label.setTextColor(Color.WHITE);
                    label.setTextSize(16);
                    label.setPadding(14, 8, 14, 8);
                    label.setBackgroundColor(Color.argb(140, 0, 0, 0));
                    FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    llp.gravity = Gravity.TOP | Gravity.LEFT;
                    llp.setMargins(10, 10, 0, 0);
                    label.setLayoutParams(llp);
                    tile.addView(label);
                    sv.getHolder().addCallback(new SurfaceHolder.Callback() {
                        @Override public void surfaceCreated(SurfaceHolder holder) {
                            holders[idx] = holder;
                            startPlayer(idx);
                        }
                        @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) {
                        }
                        @Override public void surfaceDestroyed(SurfaceHolder holder) {
                            releasePlayer(idx);
                            if (holders[idx] == holder) holders[idx] = null;
                        }
                    });
                }
                row.addView(tile);
            }
            root.addView(row);
        }
        showContent(root);
        Log.d(TAG, "layout built host=" + host + " cameras=" + names);
    }

    private String rtspUrl(int idx) {
        String stream = candidates[idx][candidateIndex[idx] % candidates[idx].length];
        return "rtsp://" + frigateHost() + ":8554/" + stream;
    }

    private void startPlayer(final int idx) {
        if (players[idx] != null || holders[idx] == null) return;
        final MediaPlayer mp = new MediaPlayer();
        players[idx] = mp;
        final String url = rtspUrl(idx);
        try {
            mp.setSurface(holders[idx].getSurface());
            mp.setDataSource(url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    Log.d(TAG, "prepared idx=" + idx + " " + p.getVideoWidth()
                            + "x" + p.getVideoHeight() + " url=" + url);
                    candidateIndex[idx] = 0;
                    p.start();
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    Log.e(TAG, "player error idx=" + idx + " what=" + what
                            + " extra=" + extra + " url=" + url);
                    releasePlayer(idx);
                    scheduleRetry(idx);
                    return true;
                }
            });
            mp.setLooping(true);
            mp.prepareAsync();
        } catch (Exception e) {
            Log.e(TAG, "startPlayer failed idx=" + idx, e);
            releasePlayer(idx);
            scheduleRetry(idx);
        }
    }

    private void scheduleRetry(final int idx) {
        if (retryScheduled[idx]) return;
        retryScheduled[idx] = true;
        candidateIndex[idx]++;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                retryScheduled[idx] = false;
                startPlayer(idx);
            }
        }, 3000);
    }

    private void releasePlayer(int idx) {
        MediaPlayer mp = players[idx];
        players[idx] = null;
        if (mp != null) {
            try { mp.release(); } catch (Exception ignored) {
            }
        }
    }

    // ---- dimming (mirrors MainActivity, device clock) ----

    private boolean isInDimWindow(long nowMs) {
        Integer start = SettingsActivity.parseTimeMinutes(
                prefs.getString(SettingsActivity.KEY_DIM_START, "22:00"));
        Integer end = SettingsActivity.parseTimeMinutes(
                prefs.getString(SettingsActivity.KEY_DIM_END, "07:00"));
        if (start == null) start = 22 * 60;
        if (end == null) end = 7 * 60;
        if (start.equals(end)) return false;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        if (start < end) return nowMin >= start && nowMin < end;
        return nowMin >= start || nowMin < end;
    }

    private boolean isTemporarilyAwake() {
        if (lastTouchUptime <= 0) return false;
        int awakeSeconds = prefs.getInt(SettingsActivity.KEY_AWAKE_SECONDS, 30);
        return SystemClock.uptimeMillis() - lastTouchUptime < awakeSeconds * 1000L;
    }

    private void applyBrightness(float brightness) {
        if (appliedBrightness == brightness) return;
        appliedBrightness = brightness;
        // Translucent black overlay (see MainActivity.applyBrightness).
        if (overlayView != null) {
            if (brightness >= 0f) {
                int alpha = Math.round((1f - brightness) * 255f);
                if (alpha < 0) alpha = 0;
                if (alpha > 255) alpha = 255;
                overlayView.setBackgroundColor(Color.argb(alpha, 0, 0, 0));
                overlayView.setVisibility(View.VISIBLE);
            } else {
                overlayView.setVisibility(View.GONE);
            }
        }
    }

    private void showContent(View content) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);
        frame.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlayView = new View(this);
        overlayView.setBackgroundColor(Color.TRANSPARENT);
        overlayView.setClickable(false);
        overlayView.setFocusable(false);
        overlayView.setVisibility(View.GONE);
        frame.addView(overlayView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(frame);
    }

    private void evaluateDim() {
        if (!prefs.getBoolean(SettingsActivity.KEY_DIM_ENABLED, true)) {
            applyBrightness(-1f);
            return;
        }
        boolean dimmed = isInDimWindow(System.currentTimeMillis()) && !isTemporarilyAwake();
        if (dimmed) {
            int pct = prefs.getInt(SettingsActivity.KEY_DIM_PCT, 20);
            float b = pct / 100f;
            if (b < 0.01f) b = 0.01f;
            if (b > 0.99f) b = 0.99f;
            applyBrightness(b);
        } else {
            applyBrightness(-1f);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            lastTouchUptime = SystemClock.uptimeMillis();
            longPressFired = false;
            evaluateDim();
            handler.removeCallbacks(redimRunnable);
            int awakeSeconds = prefs.getInt(SettingsActivity.KEY_AWAKE_SECONDS, 30);
            handler.postDelayed(redimRunnable, awakeSeconds * 1000L);
            handler.removeCallbacks(longPressRunnable);
            handler.postDelayed(longPressRunnable, 900);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            handler.removeCallbacks(longPressRunnable);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    @Override
    public void onBackPressed() {
        // Back leaves native mode entirely and returns to the dashboard,
        // keeping the saved cam_mode consistent with what is on screen.
        prefs.edit().putString(SettingsActivity.KEY_CAM_MODE,
                SettingsActivity.CAM_MODE_OFF).apply();
        finish();
    }

    @Override
    protected void onDestroy() {
        if (instance == this) instance = null;
        handler.removeCallbacksAndMessages(null);
        if (players != null) {
            for (int i = 0; i < players.length; i++) releasePlayer(i);
        }
        super.onDestroy();
    }
}
