package com.frameo.hakiosk;

import android.app.Activity;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {
    static final String PREFS = "ha_kiosk";
    static final String KEY_URL = "url";
    static final String KEY_BG_MODE = "bg_mode";
    static final String KEY_BG_HEX = "bg_hex";
    static final String KEY_BG_DETECTED = "bg_detected";
    static final String KEY_KEEP_SCREEN_ON = "keep_screen_on";
    static final String KEY_HIDE_MENUS = "hide_menus";
    static final String KEY_CENTER = "center_content";
    static final String KEY_ALLOW_MEDIA = "allow_media";
    static final String KEY_DEBUG = "debug_webview";
    static final String KEY_RELOAD_MINUTES = "reload_minutes";
    static final String KEY_TEXT_SCALE = "text_scale";
    static final String KEY_DIM_ENABLED = "dim_enabled";
    static final String KEY_DIM_START = "dim_start";
    static final String KEY_DIM_END = "dim_end";
    static final String KEY_DIM_PCT = "dim_pct";
    static final String KEY_AWAKE_SECONDS = "awake_seconds";
    static final String KEY_API_TOKEN = "api_token";
    static final String KEY_CAM_MODE = "cam_mode";
    static final String KEY_FRIGATE_URL = "frigate_url";
    static final String KEY_CAMERAS = "cameras";
    static final String CAM_MODE_OFF = "off";
    static final String CAM_MODE_WEBRTC = "webrtc";
    static final String CAM_MODE_SNAPSHOT = "snapshot";
    static final String CAM_MODE_BIRDSEYE = "birdseye";
    static final String CAM_MODE_NATIVE = "native";
    static final String KEY_CACHE_MODE = "cache_mode";
    static final String KEY_CUSTOM_JS = "custom_js";
    static final String KEY_API_ENABLED = "api_enabled";
    static final String KEY_LAST_UPDATE_CHECK = "last_update_check";
    static final String KEY_DISMISSED_UPDATE = "dismissed_update";
    static final String CACHE_DEFAULT = "default";
    static final String CACHE_NO_CACHE = "no-cache";
    static final String CACHE_ELSE_NETWORK = "cache-else-network";
    static final String BG_AUTO = "auto";
    static final String BG_MANUAL = "manual";

    private SharedPreferences prefs;
    private EditText urlField;
    private EditText bgField;
    private EditText intervalField;
    private RadioButton autoRadio;
    private RadioButton manualRadio;
    private CheckBox keepScreenBox;
    private CheckBox hideMenusBox;
    private CheckBox centerBox;
    private CheckBox mediaBox;
    private CheckBox debugBox;
    private EditText textScaleField;
    private CheckBox dimEnabledBox;
    private EditText dimStartField;
    private EditText dimEndField;
    private SeekBar dimSeek;
    private TextView dimPctLabel;
    private EditText awakeField;
    private EditText apiTokenField;
    private EditText camModeField;
    private EditText frigateUrlField;
    private EditText camerasField;
    private EditText cacheModeField;
    private CheckBox apiEnabledBox;
    private EditText customJsField;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView label(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.parseColor("#212121")));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(24), dp(24), dp(24), dp(24));
        col.setBackgroundColor(Color.parseColor("#212121"));

        TextView title = label("HA Kiosk: dashboard setup", 24, Color.WHITE);
        col.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView urlLabel = label("Dashboard URL", 16, Color.WHITE);
        LinearLayout.LayoutParams urlLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        urlLabelLp.topMargin = dp(24);
        col.addView(urlLabel, urlLabelLp);

        urlField = new EditText(this);
        urlField.setSingleLine(true);
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setHint("http://homeassistant.local:8123/lovelace/dashboard");
        urlField.setText(prefs.getString(KEY_URL, ""));
        urlField.setTextColor(Color.WHITE);
        col.addView(urlField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = label("Full Home Assistant dashboard address. Long-press the "
                + "dashboard later (or press Menu) to reopen these settings.", 13,
                Color.parseColor("#BDBDBD"));
        col.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView bgLabel = label("Background colour (shown while loading)", 16, Color.WHITE);
        LinearLayout.LayoutParams bgLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bgLabelLp.topMargin = dp(24);
        col.addView(bgLabel, bgLabelLp);

        RadioGroup bgGroup = new RadioGroup(this);
        autoRadio = new RadioButton(this);
        autoRadio.setId(View.generateViewId());
        autoRadio.setText("Auto: match Home Assistant dashboard background");
        autoRadio.setTextColor(Color.WHITE);
        manualRadio = new RadioButton(this);
        manualRadio.setId(View.generateViewId());
        manualRadio.setText("Manual colour");
        manualRadio.setTextColor(Color.WHITE);
        bgGroup.addView(autoRadio);
        bgGroup.addView(manualRadio);
        boolean manual = BG_MANUAL.equals(prefs.getString(KEY_BG_MODE, BG_AUTO));
        bgGroup.check(manual ? manualRadio.getId() : autoRadio.getId());
        col.addView(bgGroup);

        bgField = new EditText(this);
        bgField.setSingleLine(true);
        bgField.setHint("#282A28");
        bgField.setText(prefs.getString(KEY_BG_HEX, "#282A28"));
        bgField.setTextColor(Color.WHITE);
        bgField.setEnabled(manual);
        col.addView(bgField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bgGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                bgField.setEnabled(checkedId == manualRadio.getId());
            }
        });

        keepScreenBox = new CheckBox(this);
        keepScreenBox.setText("Keep screen on");
        keepScreenBox.setTextColor(Color.WHITE);
        keepScreenBox.setChecked(prefs.getBoolean(KEY_KEEP_SCREEN_ON, true));
        LinearLayout.LayoutParams keepLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        keepLp.topMargin = dp(20);
        col.addView(keepScreenBox, keepLp);

        hideMenusBox = new CheckBox(this);
        hideMenusBox.setText("Hide Home Assistant menus (sidebar and header)");
        hideMenusBox.setTextColor(Color.WHITE);
        hideMenusBox.setChecked(prefs.getBoolean(KEY_HIDE_MENUS, true));
        col.addView(hideMenusBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        centerBox = new CheckBox(this);
        centerBox.setText("Fit dashboard to screen and centre vertically");
        centerBox.setTextColor(Color.WHITE);
        centerBox.setChecked(prefs.getBoolean(KEY_CENTER, true));
        col.addView(centerBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mediaBox = new CheckBox(this);
        mediaBox.setText("Allow camera/microphone requested by the dashboard");
        mediaBox.setTextColor(Color.WHITE);
        mediaBox.setChecked(prefs.getBoolean(KEY_ALLOW_MEDIA, false));
        col.addView(mediaBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        debugBox = new CheckBox(this);
        debugBox.setText("Allow USB debugging of dashboard (diagnostics)");
        debugBox.setTextColor(Color.WHITE);
        debugBox.setChecked(prefs.getBoolean(KEY_DEBUG, false));
        col.addView(debugBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView intervalLabel = label("Auto-reload every minutes (0 = off)", 16, Color.WHITE);
        LinearLayout.LayoutParams intervalLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        intervalLp.topMargin = dp(20);
        col.addView(intervalLabel, intervalLp);

        intervalField = new EditText(this);
        intervalField.setSingleLine(true);
        intervalField.setInputType(InputType.TYPE_CLASS_NUMBER);
        intervalField.setText(String.valueOf(prefs.getInt(KEY_RELOAD_MINUTES, 0)));
        intervalField.setTextColor(Color.WHITE);
        col.addView(intervalField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView textScaleLabel = label("Text size percent (100 = HA default, 140 recommended)", 16, Color.WHITE);
        LinearLayout.LayoutParams textScaleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textScaleLp.topMargin = dp(20);
        col.addView(textScaleLabel, textScaleLp);

        textScaleField = new EditText(this);
        textScaleField.setSingleLine(true);
        textScaleField.setInputType(InputType.TYPE_CLASS_NUMBER);
        textScaleField.setText(String.valueOf(prefs.getInt(KEY_TEXT_SCALE, 140)));
        textScaleField.setTextColor(Color.WHITE);
        col.addView(textScaleField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dimEnabledBox = new CheckBox(this);
        dimEnabledBox.setText("Auto-dim at night");
        dimEnabledBox.setTextColor(Color.WHITE);
        dimEnabledBox.setChecked(prefs.getBoolean(KEY_DIM_ENABLED, true));
        LinearLayout.LayoutParams dimBoxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dimBoxLp.topMargin = dp(20);
        col.addView(dimEnabledBox, dimBoxLp);

        TextView dimStartLabel = label("Dim start time (HH:mm, device clock)", 16, Color.WHITE);
        col.addView(dimStartLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dimStartField = new EditText(this);
        dimStartField.setSingleLine(true);
        dimStartField.setHint("22:00");
        dimStartField.setText(prefs.getString(KEY_DIM_START, "22:00"));
        dimStartField.setTextColor(Color.WHITE);
        col.addView(dimStartField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView dimEndLabel = label("Dim end time (HH:mm, device clock)", 16, Color.WHITE);
        col.addView(dimEndLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dimEndField = new EditText(this);
        dimEndField.setSingleLine(true);
        dimEndField.setHint("07:00");
        dimEndField.setText(prefs.getString(KEY_DIM_END, "07:00"));
        dimEndField.setTextColor(Color.WHITE);
        col.addView(dimEndField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dimPctLabel = label("Dim brightness percent", 16, Color.WHITE);
        col.addView(dimPctLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dimSeek = new SeekBar(this);
        dimSeek.setMax(99);
        dimSeek.setProgress(prefs.getInt(KEY_DIM_PCT, 20));
        dimPctLabel.setText("Dim brightness percent: " + dimSeek.getProgress() + "%");
        dimSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                dimPctLabel.setText("Dim brightness percent: " + progress + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        col.addView(dimSeek, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView awakeLabel = label("Stay awake after touch (seconds)", 16, Color.WHITE);
        col.addView(awakeLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        awakeField = new EditText(this);
        awakeField.setSingleLine(true);
        awakeField.setInputType(InputType.TYPE_CLASS_NUMBER);
        awakeField.setText(String.valueOf(prefs.getInt(KEY_AWAKE_SECONDS, 30)));
        awakeField.setTextColor(Color.WHITE);
        col.addView(awakeField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView camModeLabel = label("Camera display mode (off, webrtc, snapshot, birdseye, native)", 16, Color.WHITE);
        LinearLayout.LayoutParams camModeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        camModeLp.topMargin = dp(20);
        col.addView(camModeLabel, camModeLp);
        camModeField = new EditText(this);
        camModeField.setSingleLine(true);
        camModeField.setInputType(InputType.TYPE_CLASS_TEXT);
        camModeField.setHint("off");
        camModeField.setText(prefs.getString(KEY_CAM_MODE, CAM_MODE_OFF));
        camModeField.setTextColor(Color.WHITE);
        col.addView(camModeField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView frigateLabel = label("Frigate URL (for camera modes)", 16, Color.WHITE);
        LinearLayout.LayoutParams frigateLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frigateLp.topMargin = dp(20);
        col.addView(frigateLabel, frigateLp);
        frigateUrlField = new EditText(this);
        frigateUrlField.setSingleLine(true);
        frigateUrlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        frigateUrlField.setHint("http://frigate.local:5000");
        frigateUrlField.setText(prefs.getString(KEY_FRIGATE_URL, ""));
        frigateUrlField.setTextColor(Color.WHITE);
        col.addView(frigateUrlField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView camerasLabel = label("Cameras, comma separated (webrtc and snapshot modes)", 16, Color.WHITE);
        LinearLayout.LayoutParams camerasLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        camerasLp.topMargin = dp(20);
        col.addView(camerasLabel, camerasLp);
        camerasField = new EditText(this);
        camerasField.setSingleLine(true);
        camerasField.setInputType(InputType.TYPE_CLASS_TEXT);
        camerasField.setHint("front_door,driveway,backyard");
        camerasField.setText(prefs.getString(KEY_CAMERAS, ""));
        camerasField.setTextColor(Color.WHITE);
        col.addView(camerasField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView cacheModeLabel = label("WebView cache mode (default, no-cache, cache-else-network)", 16, Color.WHITE);
        LinearLayout.LayoutParams cacheModeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cacheModeLp.topMargin = dp(20);
        col.addView(cacheModeLabel, cacheModeLp);
        cacheModeField = new EditText(this);
        cacheModeField.setSingleLine(true);
        cacheModeField.setInputType(InputType.TYPE_CLASS_TEXT);
        cacheModeField.setHint("default");
        cacheModeField.setText(prefs.getString(KEY_CACHE_MODE, CACHE_DEFAULT));
        cacheModeField.setTextColor(Color.WHITE);
        col.addView(cacheModeField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView customJsLabel = label("Kiosk JS (built-in shown; edit if required, clear to reset)", 16, Color.WHITE);
        LinearLayout.LayoutParams customJsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        customJsLp.topMargin = dp(20);
        col.addView(customJsLabel, customJsLp);

        final Button customJsToggle = new Button(this);
        customJsToggle.setText("Show built-in Kiosk JS");
        col.addView(customJsToggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final LinearLayout customJsSection = new LinearLayout(this);
        customJsSection.setOrientation(LinearLayout.VERTICAL);
        customJsField = new EditText(this);
        customJsField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        customJsField.setHint("Built-in kiosk JavaScript");
        customJsField.setMinLines(6);
        customJsField.setTypeface(android.graphics.Typeface.MONOSPACE);
        String storedCustomJs = prefs.getString(KEY_CUSTOM_JS, "");
        if (storedCustomJs == null || storedCustomJs.trim().isEmpty()) storedCustomJs = MainActivity.JS_KIOSK_BODY;
        customJsField.setText(storedCustomJs);
        customJsField.setTextColor(Color.WHITE);
        customJsSection.addView(customJsField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView customJsHint = label("This JavaScript hides HA menus/sidebar, fits and centres "
                + "the dashboard and matches backgrounds. When changed it runs instead of the "
                + "built-in code. Clearing the field restores the built-in. Invalid JS only "
                + "disables these tweaks; the dashboard still loads.", 13,
                Color.parseColor("#BDBDBD"));
        customJsSection.addView(customJsHint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        boolean hasCustomJs = !storedCustomJs.trim().equals(MainActivity.JS_KIOSK_BODY.trim());
        customJsSection.setVisibility(hasCustomJs ? View.VISIBLE : View.GONE);
        customJsToggle.setText(hasCustomJs ? "Hide Kiosk JS" : "Show built-in Kiosk JS");
        col.addView(customJsSection, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        customJsToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean showing = customJsSection.getVisibility() == View.VISIBLE;
                customJsSection.setVisibility(showing ? View.GONE : View.VISIBLE);
                customJsToggle.setText(showing ? "Show built-in Kiosk JS" : "Hide Kiosk JS");
            }
        });



        TextView webSetupLabel = label("Web setup (configure from your phone)", 16, Color.WHITE);
        LinearLayout.LayoutParams webSetupLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        webSetupLp.topMargin = dp(20);
        col.addView(webSetupLabel, webSetupLp);

        String lanIp = "";
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network net = cm != null ? cm.getActiveNetwork() : null;
            LinkProperties lp = net != null ? cm.getLinkProperties(net) : null;
            if (lp != null) {
                for (LinkAddress la : lp.getLinkAddresses()) {
                    if (la.getAddress() instanceof java.net.Inet4Address) {
                        lanIp = la.getAddress().getHostAddress();
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        String webSetupHint = lanIp.isEmpty()
                ? "Open this page in your phone browser: /setup on port 8765 of this device."
                : "Scan the QR code shown on the next screen with your phone, or open http://"
                        + lanIp + ":8765/setup in your phone browser.";
        TextView webSetupHintView = label(webSetupHint, 13, Color.parseColor("#BDBDBD"));
        col.addView(webSetupHintView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button webSetupButton = new Button(this);
        webSetupButton.setText("Show QR code / web setup");
        LinearLayout.LayoutParams webSetupBtnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        webSetupBtnLp.topMargin = dp(8);
        col.addView(webSetupButton, webSetupBtnLp);
        webSetupButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putBoolean(KEY_API_ENABLED, true).apply();
                Intent intent = new Intent(SettingsActivity.this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                intent.putExtra("show_setup", true);
                startActivity(intent);
                finish();
            }
        });

        apiEnabledBox = new CheckBox(this);
        apiEnabledBox.setText("LAN API/MCP server (includes web setup page and web camera modes)");
        apiEnabledBox.setTextColor(Color.WHITE);
        apiEnabledBox.setTextSize(16);
        apiEnabledBox.setChecked(prefs.getBoolean(KEY_API_ENABLED, true));
        LinearLayout.LayoutParams apiEnabledLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        apiEnabledLp.topMargin = dp(20);
        col.addView(apiEnabledBox, apiEnabledLp);
        TextView apiEnabledHint = label("Turn off to close port 8765 entirely. "
                + "Re-enable here in native settings.", 13, Color.parseColor("#BDBDBD"));
        col.addView(apiEnabledHint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView apiLabel = label("LAN API/MCP token (blank = open on your home network)", 16, Color.WHITE);
        LinearLayout.LayoutParams apiLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        apiLp.topMargin = dp(20);
        col.addView(apiLabel, apiLp);
        apiTokenField = new EditText(this);
        apiTokenField.setSingleLine(true);
        apiTokenField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        apiTokenField.setHint("optional token");
        apiTokenField.setText(prefs.getString(KEY_API_TOKEN, ""));
        apiTokenField.setTextColor(Color.WHITE);
        col.addView(apiTokenField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button save = new Button(this);
        save.setText("Save and open dashboard");
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveLp.topMargin = dp(28);
        col.addView(save, saveLp);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                saveAndOpen();
            }
        });

        if (!prefs.getString(KEY_URL, "").isEmpty()) {
            Button cancel = new Button(this);
            cancel.setText("Cancel");
            col.addView(cancel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    finish();
                }
            });
        }

        EditText[] doneFields = {urlField, bgField, intervalField, textScaleField,
                dimStartField, dimEndField, awakeField, frigateUrlField, camerasField,
                camModeField, cacheModeField};
        for (EditText f : doneFields) applyDoneAction(f);

        FrameLayout rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(Color.parseColor("#212121"));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#212121"));
        scroll.addView(col);
        rootFrame.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Floating "Hide keyboard" button: only visible while the soft
        // keyboard is up (visible window height shrinks with adjustResize),
        // so there is always a tappable way to dismiss it on this panel.
        final Button hideKbFloat = new Button(this);
        hideKbFloat.setText("Hide keyboard");
        FrameLayout.LayoutParams floatLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        floatLp.gravity = Gravity.BOTTOM | Gravity.END;
        floatLp.setMargins(0, 0, dp(16), dp(16));
        hideKbFloat.setLayoutParams(floatLp);
        hideKbFloat.setVisibility(View.GONE);
        hideKbFloat.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                View f = getCurrentFocus();
                hideKeyboard(f != null ? f : v);
            }
        });
        rootFrame.addView(hideKbFloat);
        rootFrame.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            private int lastVisibleHeight = 0;
            @Override public void onGlobalLayout() {
                android.graphics.Rect r = new android.graphics.Rect();
                rootFrame.getWindowVisibleDisplayFrame(r);
                int visible = r.bottom - r.top;
                if (lastVisibleHeight != 0 && Math.abs(visible - lastVisibleHeight) > 150) {
                    hideKbFloat.setVisibility(visible < lastVisibleHeight ? View.VISIBLE : View.GONE);
                }
                lastVisibleHeight = visible;
            }
        });
        setContentView(rootFrame);
    }

    private void hideKeyboard(View v) {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && v != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            if (v != null) v.clearFocus();
        } catch (Exception ignored) {
        }
    }

    private void applyDoneAction(final EditText field) {
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    hideKeyboard(v);
                    return true;
                }
                return false;
            }
        });
    }

    private void saveAndOpen() {
        String url = urlField.getText().toString().trim();
        if (url.isEmpty()) {
            Toast.makeText(this, "Enter the dashboard URL", Toast.LENGTH_LONG).show();
            return;
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://" + url;
        }
        boolean manual = manualRadio.isChecked();
        String bgHex = bgField.getText().toString().trim();
        if (manual) {
            String normalized = normalizeHex(bgHex);
            if (normalized == null) {
                Toast.makeText(this, "Background must be a hex colour like #282A28",
                        Toast.LENGTH_LONG).show();
                return;
            }
            bgHex = normalized;
        }
        int minutes = 0;
        try {
            minutes = Integer.parseInt(intervalField.getText().toString().trim());
            if (minutes < 0) minutes = 0;
        } catch (Exception ignored) {
            minutes = 0;
        }
        String camMode = camModeField.getText().toString().trim().toLowerCase();
        if (!CAM_MODE_OFF.equals(camMode) && !CAM_MODE_WEBRTC.equals(camMode)
                && !CAM_MODE_SNAPSHOT.equals(camMode) && !CAM_MODE_BIRDSEYE.equals(camMode)
                && !CAM_MODE_NATIVE.equals(camMode)) {
            Toast.makeText(this, "Camera mode must be off, webrtc, snapshot, birdseye or native",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String frigateUrl = frigateUrlField.getText().toString().trim();
        if (!frigateUrl.isEmpty() && !frigateUrl.startsWith("http://")
                && !frigateUrl.startsWith("https://")) {
            frigateUrl = "http://" + frigateUrl;
        }
        String cameras = camerasField.getText().toString().trim();
        String customJs = customJsField.getText().toString();
        String cacheMode = cacheModeField.getText().toString().trim().toLowerCase();
        if (!CACHE_DEFAULT.equals(cacheMode) && !CACHE_NO_CACHE.equals(cacheMode)
                && !CACHE_ELSE_NETWORK.equals(cacheMode)) {
            Toast.makeText(this, "Cache mode must be default, no-cache or cache-else-network",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Integer dimStartMin = parseTimeMinutes(dimStartField.getText().toString());
        Integer dimEndMin = parseTimeMinutes(dimEndField.getText().toString());
        if (dimStartMin == null || dimEndMin == null) {
            Toast.makeText(this, "Dim times must be HH:mm (for example 22:00)",
                    Toast.LENGTH_LONG).show();
            return;
        }
        prefs.edit()
                .putString(KEY_URL, url)
                .putString(KEY_BG_MODE, manual ? BG_MANUAL : BG_AUTO)
                .putString(KEY_BG_HEX, bgHex)
                .putBoolean(KEY_KEEP_SCREEN_ON, keepScreenBox.isChecked())
                .putBoolean(KEY_HIDE_MENUS, hideMenusBox.isChecked())
                .putBoolean(KEY_CENTER, centerBox.isChecked())
                .putBoolean(KEY_ALLOW_MEDIA, mediaBox.isChecked())
                .putBoolean(KEY_DEBUG, debugBox.isChecked())
                .putInt(KEY_RELOAD_MINUTES, minutes)
                .putInt(KEY_TEXT_SCALE, parseTextScale())
                .putBoolean(KEY_DIM_ENABLED, dimEnabledBox.isChecked())
                .putString(KEY_DIM_START, formatMinutes(dimStartMin))
                .putString(KEY_DIM_END, formatMinutes(dimEndMin))
                .putInt(KEY_DIM_PCT, dimSeek.getProgress())
                .putInt(KEY_AWAKE_SECONDS, parseAwake())
                .putString(KEY_API_TOKEN, apiTokenField.getText().toString().trim())
                .putString(KEY_CAM_MODE, camMode)
                .putString(KEY_FRIGATE_URL, frigateUrl)
                .putString(KEY_CAMERAS, cameras)
                .putString(KEY_CACHE_MODE, cacheMode)
                .putString(KEY_CUSTOM_JS, customJs)
                .putBoolean(KEY_API_ENABLED, apiEnabledBox.isChecked())
                .apply();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    static Integer parseTimeMinutes(String s) {
        if (s == null) return null;
        String[] p = s.trim().split(":");
        if (p.length != 2) return null;
        try {
            int h = Integer.parseInt(p[0]);
            int m = Integer.parseInt(p[1]);
            if (h < 0 || h > 23 || m < 0 || m > 59) return null;
            return h * 60 + m;
        } catch (Exception e) {
            return null;
        }
    }

    static String formatMinutes(int mins) {
        return String.format("%02d:%02d", mins / 60, mins % 60);
    }

    private int parseAwake() {
        try {
            int v = Integer.parseInt(awakeField.getText().toString().trim());
            if (v < 1) return 1;
            if (v > 3600) return 3600;
            return v;
        } catch (Exception e) {
            return 30;
        }
    }

    private int parseTextScale() {
        try {
            int v = Integer.parseInt(textScaleField.getText().toString().trim());
            if (v < 50) return 50;
            if (v > 300) return 300;
            return v;
        } catch (Exception e) {
            return 140;
        }
    }

    static String normalizeHex(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.startsWith("#")) {
            try {
                Color.parseColor(s);
                return s.toUpperCase();
            } catch (Exception e) {
                return null;
            }
        }
        if (s.matches("[0-9a-fA-F]{6}")) {
            return ("#" + s).toUpperCase();
        }
        return null;
    }
}
