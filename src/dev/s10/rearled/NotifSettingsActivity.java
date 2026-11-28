package dev.s10.rearled;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class NotifSettingsActivity extends Activity {

    private SharedPreferences prefs;
    private TextView appCountSub, patternCountSub, defaultColorBadge, accessSub;
    private TextView lblBlink, lblSolid;
    private LinearLayout blinkRadioWrap, solidRadioWrap;
    private LinearLayout blinkSliderBox;
    private SeekBar blinkBar, durationBar;
    private TextView blinkValue, durationTitle, durationValue;
    private boolean updatingDurationBar = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LedController.ensureDefaults(this);
        prefs = getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDynamicText();
    }

    private boolean isNotifListenerEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName cn = new ComponentName(this, NotifLedService.class);
        return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString());
    }

    private int countConfiguredApps() {
        int c = 0;
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(LedController.PREFIX_APP)) {
                String val = prefs.getString(key, "OFF");
                if (val != null && !"OFF".equals(val)) c++;
            }
        }
        return c;
    }

    private void refreshDynamicText() {
        if (appCountSub != null) {
            int n = countConfiguredApps();
            appCountSub.setText(n + (n == 1 ? " app configured" : " apps configured"));
        }
        if (patternCountSub != null) {
            int p = PatternStore.loadRules(this).size();
            patternCountSub.setText(p == 0 ? "Match keywords or callers" : p + (p == 1 ? " rule configured" : " rules configured"));
        }
        if (accessSub != null) {
            if (isNotifListenerEnabled()) {
                accessSub.setText("Allowed");
                accessSub.setTextColor(OneUiKit.blue(this));
            } else {
                accessSub.setText("Not allowed • Tap to enable");
                accessSub.setTextColor(OneUiKit.danger(this));
            }
        }
    }

    private void styleColorPill(TextView tv, String colorName) {
        tv.setText(LedController.colorDisplayName(colorName));
        if ("OFF".equals(colorName)) {
            tv.setTextColor(OneUiKit.textSub(this));
            tv.setBackground(OneUiKit.rounded(this, OneUiKit.pillOff(this), 16, 0, 0));
        } else {
            boolean lightBg = "WHITE".equals(colorName) || "YELLOW".equals(colorName) || "CYAN".equals(colorName);
            tv.setTextColor(lightBg ? Color.BLACK : Color.WHITE);
            tv.setBackground(OneUiKit.rounded(this, LedController.colorToUiHex(colorName), 16, 0, 0));
        }
    }

    private LinearLayout makeRow(String title, String sub, View rightView, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 16), OneUiKit.dp(this, 20), OneUiKit.dp(this, 16));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(OneUiKit.textPrimary(this));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        textCol.addView(t);

        if (sub != null) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextColor(OneUiKit.textSub(this));
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            s.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
            s.setTag("sub");
            textCol.addView(s);
        }

        row.addView(textCol);
        if (rightView != null) row.addView(rightView);
        if (click != null) {
            row.setBackground(OneUiKit.ripple(this, null, 20));
            row.setOnClickListener(click);
        }
        return row;
    }

    private void buildUi() {
        OneUiKit.CollapsingScaffold scaffold = new OneUiKit.CollapsingScaffold(this, "Notifications LED", true);
        LinearLayout content = scaffold.content;

        // === MASTER PILL BAR (On / Off) ===
        boolean enabled = prefs.getBoolean(LedController.KEY_NOTIF_ENABLED, true);
        LinearLayout masterBar = new LinearLayout(this);
        masterBar.setOrientation(LinearLayout.HORIZONTAL);
        masterBar.setGravity(Gravity.CENTER_VERTICAL);
        masterBar.setPadding(OneUiKit.dp(this, 24), OneUiKit.dp(this, 16), OneUiKit.dp(this, 20), OneUiKit.dp(this, 16));
        LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mbLp.setMargins(0, 0, 0, OneUiKit.dp(this, 14));
        masterBar.setLayoutParams(mbLp);

        TextView masterText = new TextView(this);
        masterText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        masterText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        masterText.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        masterBar.addView(masterText);

        OneUiKit.OneUiSwitch masterSwitch = new OneUiKit.OneUiSwitch(this);
        masterSwitch.setOnBlueBackground(true);
        masterSwitch.setChecked(enabled);
        masterBar.addView(masterSwitch);

        Runnable syncMaster = () -> {
            boolean on = masterSwitch.isChecked();
            masterText.setText(on ? "On" : "Off");
            masterText.setTextColor(on ? Color.WHITE : OneUiKit.textPrimary(this));
            masterBar.setBackground(OneUiKit.ripple(this,
                    OneUiKit.rounded(this, on ? OneUiKit.blue(this) : OneUiKit.card(this), 26, 0, 0), 26));
        };
        syncMaster.run();
        masterSwitch.setOnCheckedChangeListener((sw, isChecked) -> {
            prefs.edit().putBoolean(LedController.KEY_NOTIF_ENABLED, isChecked).apply();
            syncMaster.run();
        });
        masterBar.setOnClickListener(v -> masterSwitch.toggle());
        content.addView(masterBar);

        // === CARD 1: APP COLORS ===
        LinearLayout appsCard = OneUiKit.makeCard(this);

        TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextColor(OneUiKit.textSub(this));
        chevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        LinearLayout appsRow = makeRow("App notification colors", "0 apps configured", chevron,
                v -> startActivity(new Intent(this, AppPickerActivity.class)));
        appCountSub = appsRow.findViewWithTag("sub");
        appsCard.addView(appsRow);
        appsCard.addView(OneUiKit.makeDivider(this));

        TextView chevron2 = new TextView(this);
        chevron2.setText("›");
        chevron2.setTextColor(OneUiKit.textSub(this));
        chevron2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        LinearLayout patRow = makeRow("Custom keyword patterns", "Match keywords or callers", chevron2,
                v -> startActivity(new Intent(this, PatternRulesActivity.class)));
        patternCountSub = patRow.findViewWithTag("sub");
        appsCard.addView(patRow);
        appsCard.addView(OneUiKit.makeDivider(this));

        String defCol = prefs.getString(LedController.KEY_DEFAULT_COLOR, "OFF");
        defaultColorBadge = new TextView(this);
        defaultColorBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        defaultColorBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        defaultColorBadge.setGravity(Gravity.CENTER);
        defaultColorBadge.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 6), OneUiKit.dp(this, 14), OneUiKit.dp(this, 6));
        styleColorPill(defaultColorBadge, defCol);
        appsCard.addView(makeRow("Other apps color", "Fallback for unlisted apps", defaultColorBadge, v -> {
            String cur = prefs.getString(LedController.KEY_DEFAULT_COLOR, "OFF");
            OneUiKit.showColorSwatchDialog(this, "Other apps color", cur, chosen -> {
                prefs.edit().putString(LedController.KEY_DEFAULT_COLOR, chosen).apply();
                styleColorPill(defaultColorBadge, chosen);
            });
        }));
        content.addView(appsCard);

        // === CARD 2: LIGHT STYLE (Both Sliders Always Visible, Blinks Greyed Out in Solid + Test Button Here!) ===
        content.addView(OneUiKit.makeSubheader(this, "Light style"));
        LinearLayout styleCard = OneUiKit.makeCard(this);

        LinearLayout styleRow = new LinearLayout(this);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        styleRow.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 16), OneUiKit.dp(this, 14), OneUiKit.dp(this, 12));

        TextView[] lb = new TextView[1], ls = new TextView[1];
        blinkRadioWrap = new LinearLayout(this);
        solidRadioWrap = new LinearLayout(this);

        styleRow.addView(makeStyleCol("Blink", lb, blinkRadioWrap, v -> selectStyle("BLINK")));
        styleRow.addView(makeStyleCol("Solid", ls, solidRadioWrap, v -> selectStyle("SOLID")));
        lblBlink = lb[0]; lblSolid = ls[0];
        styleCard.addView(styleRow);
        styleCard.addView(OneUiKit.makeDivider(this));

        // Slider 1: Blinks per notification (greyed out when Solid is chosen!)
        int savedBlinks = prefs.getInt(LedController.KEY_BLINK_COUNT, 4);
        blinkSliderBox = new LinearLayout(this);
        blinkSliderBox.setOrientation(LinearLayout.VERTICAL);
        blinkSliderBox.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 14), OneUiKit.dp(this, 14), OneUiKit.dp(this, 8));
        LinearLayout bh = new LinearLayout(this);
        bh.setPadding(OneUiKit.dp(this, 8), 0, OneUiKit.dp(this, 8), 0);
        TextView bt = new TextView(this);
        bt.setText("Blinks per notification");
        bt.setTextColor(OneUiKit.textPrimary(this));
        bt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        bt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        blinkValue = new TextView(this);
        blinkValue.setText(savedBlinks + "x");
        blinkValue.setTextColor(OneUiKit.blue(this));
        blinkValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        bh.addView(bt); bh.addView(blinkValue);
        blinkSliderBox.addView(bh);

        blinkBar = new SeekBar(this);
        blinkBar.setMax(9);
        blinkBar.setProgress(savedBlinks - 1);
        OneUiKit.styleSeekBar(this, blinkBar);
        blinkBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int c = p + 1;
                blinkValue.setText(c + "x");
                prefs.edit().putInt(LedController.KEY_BLINK_COUNT, c).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        blinkSliderBox.addView(blinkBar);
        styleCard.addView(blinkSliderBox);

        // Slider 2: Light duration (Blink: 0.2s–3.0s per blink | Solid: 1s–15s)
        LinearLayout durBox = new LinearLayout(this);
        durBox.setOrientation(LinearLayout.VERTICAL);
        durBox.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 8), OneUiKit.dp(this, 14), OneUiKit.dp(this, 12));
        LinearLayout dh = new LinearLayout(this);
        dh.setPadding(OneUiKit.dp(this, 8), 0, OneUiKit.dp(this, 8), 0);
        durationTitle = new TextView(this);
        durationTitle.setTextColor(OneUiKit.textPrimary(this));
        durationTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        durationTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        durationValue = new TextView(this);
        durationValue.setTextColor(OneUiKit.blue(this));
        durationValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        dh.addView(durationTitle); dh.addView(durationValue);
        durBox.addView(dh);

        durationBar = new SeekBar(this);
        OneUiKit.styleSeekBar(this, durationBar);
        durationBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (updatingDurationBar) return;
                boolean isSolid = "SOLID".equals(prefs.getString(LedController.KEY_NOTIF_STYLE, "BLINK"));
                if (isSolid) {
                    int secs = p + 1;
                    durationValue.setText(secs + " s");
                    prefs.edit().putInt(LedController.KEY_SOLID_SECONDS, secs).apply();
                } else {
                    int ms = (p + 1) * 200; // 200ms to 3000ms (0.2s - 3.0s)
                    durationValue.setText(String.format(Locale.US, "%.1f s", ms / 1000f));
                    prefs.edit().putInt(LedController.KEY_BLINK_ON_MS, ms).apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        durBox.addView(durationBar);
        styleCard.addView(durBox);

        // Centered One UI Pill "Test" button inside Light style card
        TextView testBtn = OneUiKit.makeOneUiPillButton(this, "Test", v -> {
            String color = prefs.getString(LedController.PREFIX_APP + "com.discord", "BLUE");
            if ("OFF".equals(color)) color = "CYAN";
            String style = prefs.getString(LedController.KEY_NOTIF_STYLE, "BLINK");
            Toast.makeText(this, "Testing " + style.toLowerCase() + " (" + LedController.colorDisplayName(color) + ")", Toast.LENGTH_SHORT).show();
            LedController.triggerNotificationLed(this, color);
        });
        styleCard.addView(testBtn);

        content.addView(styleCard);

        // === CARD 3: OPTIONS ===
        content.addView(OneUiKit.makeSubheader(this, "Options"));
        LinearLayout optCard = OneUiKit.makeCard(this);

        OneUiKit.OneUiSwitch swScreenOff = new OneUiKit.OneUiSwitch(this);
        swScreenOff.setChecked(prefs.getBoolean(LedController.KEY_SCREEN_OFF_ONLY, true));
        swScreenOff.setOnCheckedChangeListener((sw, isChecked) ->
                prefs.edit().putBoolean(LedController.KEY_SCREEN_OFF_ONLY, isChecked).apply());
        optCard.addView(makeRow("Only when screen is off", "Don't light up while using your phone", swScreenOff,
                v -> swScreenOff.toggle()));
        optCard.addView(OneUiKit.makeDivider(this));

        OneUiKit.OneUiSwitch swFaceDown = new OneUiKit.OneUiSwitch(this);
        swFaceDown.setChecked(prefs.getBoolean(LedController.KEY_FACE_DOWN_ONLY, false));
        swFaceDown.setOnCheckedChangeListener((sw, isChecked) ->
                prefs.edit().putBoolean(LedController.KEY_FACE_DOWN_ONLY, isChecked).apply());
        optCard.addView(makeRow("Only when face down", "Only blink when screen is facing down", swFaceDown,
                v -> swFaceDown.toggle()));
        optCard.addView(OneUiKit.makeDivider(this));

        OneUiKit.OneUiSwitch swDnd = new OneUiKit.OneUiSwitch(this);
        swDnd.setChecked(prefs.getBoolean(LedController.KEY_RESPECT_DND, true));
        swDnd.setOnCheckedChangeListener((sw, isChecked) ->
                prefs.edit().putBoolean(LedController.KEY_RESPECT_DND, isChecked).apply());
        optCard.addView(makeRow("Respect Do Not Disturb", "Don't light up while Do Not Disturb is on", swDnd,
                v -> swDnd.toggle()));
        optCard.addView(OneUiKit.makeDivider(this));

        LinearLayout accessRow = makeRow("Notification access", "Checking...", null,
                v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        accessSub = accessRow.findViewWithTag("sub");
        optCard.addView(accessRow);

        content.addView(optCard);

        setContentView(scaffold.root);
        selectStyle(prefs.getString(LedController.KEY_NOTIF_STYLE, "BLINK"));
        refreshDynamicText();
    }

    private LinearLayout makeStyleCol(String label, TextView[] outLbl, LinearLayout radioWrap, View.OnClickListener click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.setPadding(OneUiKit.dp(this, 8), OneUiKit.dp(this, 6), OneUiKit.dp(this, 8), OneUiKit.dp(this, 6));
        col.setBackground(OneUiKit.ripple(this, null, 16));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(OneUiKit.textSub(this));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        outLbl[0] = tv;
        col.addView(tv);

        radioWrap.setGravity(Gravity.CENTER);
        radioWrap.setPadding(0, OneUiKit.dp(this, 12), 0, OneUiKit.dp(this, 2));
        col.addView(radioWrap);

        col.setOnClickListener(click);
        return col;
    }

    private void selectStyle(String style) {
        prefs.edit().putString(LedController.KEY_NOTIF_STYLE, style).apply();
        boolean isBlink = !"SOLID".equals(style);

        lblBlink.setTextColor(isBlink ? OneUiKit.textPrimary(this) : OneUiKit.textSub(this));
        lblSolid.setTextColor(!isBlink ? OneUiKit.textPrimary(this) : OneUiKit.textSub(this));

        blinkRadioWrap.removeAllViews();
        blinkRadioWrap.addView(OneUiKit.makeRadioCircle(this, isBlink));
        solidRadioWrap.removeAllViews();
        solidRadioWrap.addView(OneUiKit.makeRadioCircle(this, !isBlink));

        // Always visible, greyed out & disabled when Solid is selected
        blinkSliderBox.setAlpha(isBlink ? 1.0f : 0.35f);
        blinkBar.setEnabled(isBlink);

        updatingDurationBar = true;
        if (isBlink) {
            int ms = Math.max(200, Math.min(3000, prefs.getInt(LedController.KEY_BLINK_ON_MS, 400)));
            durationTitle.setText("Blink light duration");
            durationBar.setMax(14); // 15 steps: 0.2s .. 3.0s
            durationBar.setProgress((ms / 200) - 1);
            durationValue.setText(String.format(Locale.US, "%.1f s", ms / 1000f));
        } else {
            int secs = Math.max(1, Math.min(15, prefs.getInt(LedController.KEY_SOLID_SECONDS, 3)));
            durationTitle.setText("Solid light duration");
            durationBar.setMax(14); // 15 steps: 1s .. 15s
            durationBar.setProgress(secs - 1);
            durationValue.setText(secs + " s");
        }
        updatingDurationBar = false;
    }
}
