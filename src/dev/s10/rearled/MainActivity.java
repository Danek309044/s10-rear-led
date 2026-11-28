package dev.s10.rearled;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_BODY_SENSORS = 101;

    private SensorManager sensorManager;
    private Sensor sRed, sGreen, sBlue, sIr;
    private SharedPreferences prefs;

    private final SensorEventListener noopListener = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent event) {}
        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    };

    private boolean redOn = false, greenOn = false, blueOn = false, irOn = false;
    private String activeMode = "NONE";
    private int stepIndex = 0;
    private int intervalMs = 180;
    private boolean strobePhase = false;
    private boolean strobeR = true, strobeG = false, strobeB = false, strobeIr = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private OneUiKit.OneUiSwitch notifSwitch, recTallySwitch;
    private View tileRed, tileGreen, tileBlue, tileIr;
    private TextView lblPolice, lblRainbow, lblStrobe;
    private LinearLayout radioPoliceWrap, radioRainbowWrap, radioStrobeWrap;
    private TextView speedValue;

    private final BroadcastReceiver turnOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (ManualLedNotifier.ACTION_TURN_OFF.equals(intent.getAction())) {
                stopMode();
                applyLeds(false, false, false, false);
            }
        }
    };

    private final Runnable modeRunnable = new Runnable() {
        @Override
        public void run() {
            if ("POLICE".equals(activeMode)) {
                boolean isRed = (stepIndex % 2 == 0);
                applyLeds(isRed, false, !isRed, false);
                stepIndex++;
                handler.postDelayed(this, intervalMs);
            } else if ("RAINBOW".equals(activeMode)) {
                switch (stepIndex % 7) {
                    case 0: applyLeds(true,  false, false, false); break;
                    case 1: applyLeds(true,  true,  false, false); break;
                    case 2: applyLeds(false, true,  false, false); break;
                    case 3: applyLeds(false, true,  true,  false); break;
                    case 4: applyLeds(false, false, true,  false); break;
                    case 5: applyLeds(true,  false, true,  false); break;
                    case 6: applyLeds(true,  true,  true,  false); break;
                }
                stepIndex++;
                handler.postDelayed(this, intervalMs);
            } else if ("STROBE".equals(activeMode)) {
                strobePhase = !strobePhase;
                if (strobePhase) {
                    applyLeds(strobeR, strobeG, strobeB, strobeIr);
                } else {
                    applyLeds(false, false, false, false);
                }
                handler.postDelayed(this, intervalMs);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LedController.ensureDefaults(this);
        prefs = getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            sRed   = sensorManager.getDefaultSensor(LedController.SENSOR_RED);
            sGreen = sensorManager.getDefaultSensor(LedController.SENSOR_GREEN);
            sBlue  = sensorManager.getDefaultSensor(LedController.SENSOR_BLUE);
            sIr    = sensorManager.getDefaultSensor(LedController.SENSOR_IR);
        }

        buildUi();
        checkPermission();
        IntentFilter filter = new IntentFilter(ManualLedNotifier.ACTION_TURN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(turnOffReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(turnOffReceiver, filter);
        }
        updateUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (notifSwitch != null) {
            notifSwitch.setChecked(prefs.getBoolean(LedController.KEY_NOTIF_ENABLED, true));
        }
        if (recTallySwitch != null) {
            recTallySwitch.setChecked(prefs.getBoolean(LedController.KEY_REC_TALLY_ENABLED, false));
        }
    }

    private void checkPermission() {
        if (checkSelfPermission(Manifest.permission.BODY_SENSORS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BODY_SENSORS}, REQ_BODY_SENSORS);
        }
    }

    private LinearLayout makeSquircleTile(String label, View[] outTile, View.OnClickListener click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.setPadding(OneUiKit.dp(this, 4), OneUiKit.dp(this, 6), OneUiKit.dp(this, 4), OneUiKit.dp(this, 6));
        col.setBackground(OneUiKit.ripple(this, null, 16));

        View sq = new View(this);
        int sz = OneUiKit.dp(this, 56);
        sq.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        outTile[0] = sq;
        col.addView(sq);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(OneUiKit.textSub(this));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        tv.setPadding(0, OneUiKit.dp(this, 8), 0, 0);
        col.addView(tv);

        col.setOnClickListener(click);
        return col;
    }

    private LinearLayout makeEffectOption(String label, TextView[] outLbl, LinearLayout[] outRadioWrap, View.OnClickListener click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.setPadding(OneUiKit.dp(this, 6), OneUiKit.dp(this, 10), OneUiKit.dp(this, 6), OneUiKit.dp(this, 10));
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

        LinearLayout radioWrap = new LinearLayout(this);
        radioWrap.setGravity(Gravity.CENTER);
        radioWrap.setPadding(0, OneUiKit.dp(this, 14), 0, OneUiKit.dp(this, 4));
        outRadioWrap[0] = radioWrap;
        col.addView(radioWrap);

        col.setOnClickListener(click);
        return col;
    }

    private void buildUi() {
        OneUiKit.CollapsingScaffold scaffold = new OneUiKit.CollapsingScaffold(this, "Rear LED", false);

        TextView overflow = new TextView(this);
        overflow.setText("⋮");
        overflow.setTextColor(OneUiKit.textPrimary(this));
        overflow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        overflow.setPadding(OneUiKit.dp(this, 12), OneUiKit.dp(this, 6), OneUiKit.dp(this, 10), OneUiKit.dp(this, 6));
        overflow.setBackground(OneUiKit.rippleCircle(this));
        overflow.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add(0, 1, 0, "Sensor monitor");
            menu.getMenu().add(0, 2, 1, "About Rear LED");
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    startActivity(new Intent(this, SensorMonitorActivity.class));
                } else {
                    startActivity(new Intent(this, AboutActivity.class));
                }
                return true;
            });
            menu.show();
        });
        scaffold.rightSlot.addView(overflow);

        LinearLayout content = scaffold.content;

        // === CARD 1: NOTIFICATIONS LED ===
        LinearLayout notifCard = OneUiKit.makeCard(this);
        LinearLayout notifRow = new LinearLayout(this);
        notifRow.setOrientation(LinearLayout.HORIZONTAL);
        notifRow.setGravity(Gravity.CENTER_VERTICAL);
        notifRow.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 16), OneUiKit.dp(this, 18), OneUiKit.dp(this, 16));

        TextView notifTitle = new TextView(this);
        notifTitle.setText("Notifications LED");
        notifTitle.setTextColor(OneUiKit.textPrimary(this));
        notifTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        notifTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        notifTitle.setOnClickListener(v -> startActivity(new Intent(this, NotifSettingsActivity.class)));
        notifRow.addView(notifTitle);

        View vDiv = new View(this);
        vDiv.setBackgroundColor(OneUiKit.divider(this));
        LinearLayout.LayoutParams vdLp = new LinearLayout.LayoutParams(OneUiKit.dp(this, 1), OneUiKit.dp(this, 22));
        vdLp.setMargins(OneUiKit.dp(this, 12), 0, OneUiKit.dp(this, 14), 0);
        vDiv.setLayoutParams(vdLp);
        notifRow.addView(vDiv);

        notifSwitch = new OneUiKit.OneUiSwitch(this);
        notifSwitch.setChecked(prefs.getBoolean(LedController.KEY_NOTIF_ENABLED, true));
        notifSwitch.setOnCheckedChangeListener((sw, isChecked) ->
                prefs.edit().putBoolean(LedController.KEY_NOTIF_ENABLED, isChecked).apply());
        notifRow.addView(notifSwitch);

        notifCard.setBackground(OneUiKit.ripple(this, OneUiKit.rounded(this, OneUiKit.card(this), 26, 0, 0), 26));
        notifCard.addView(notifRow);
        notifCard.setOnClickListener(v -> startActivity(new Intent(this, NotifSettingsActivity.class)));
        content.addView(notifCard);

        // === CARD 1B: RECORDING INDICATOR (REC Tally Light) ===
        LinearLayout recCard = OneUiKit.makeCard(this);
        recCard.setBackground(OneUiKit.ripple(this, OneUiKit.rounded(this, OneUiKit.card(this), 26, 0, 0), 26));
        LinearLayout recRow = new LinearLayout(this);
        recRow.setOrientation(LinearLayout.HORIZONTAL);
        recRow.setGravity(Gravity.CENTER_VERTICAL);
        recRow.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 14), OneUiKit.dp(this, 18), OneUiKit.dp(this, 14));

        LinearLayout recTextCol = new LinearLayout(this);
        recTextCol.setOrientation(LinearLayout.VERTICAL);
        recTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView recTitle = new TextView(this);
        recTitle.setText("Recording indicator");
        recTitle.setTextColor(OneUiKit.textPrimary(this));
        recTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        recTextCol.addView(recTitle);

        TextView recSub = new TextView(this);
        recSub.setText("Blink red LED while recording video");
        recSub.setTextColor(OneUiKit.textSub(this));
        recSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        recSub.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
        recTextCol.addView(recSub);
        recRow.addView(recTextCol);

        recTallySwitch = new OneUiKit.OneUiSwitch(this);
        recTallySwitch.setChecked(prefs.getBoolean(LedController.KEY_REC_TALLY_ENABLED, false));
        recTallySwitch.setOnCheckedChangeListener((sw, isChecked) ->
                prefs.edit().putBoolean(LedController.KEY_REC_TALLY_ENABLED, isChecked).apply());
        recRow.addView(recTallySwitch);

        recCard.addView(recRow);
        recCard.setOnClickListener(v -> recTallySwitch.toggle());
        content.addView(recCard);

        // === CARD 2: MANUAL LED CONTROL (Clean 4 Squircles + Divider + Centered "Turn off") ===
        content.addView(OneUiKit.makeSubheader(this, "Manual LED Control"));
        LinearLayout manualCard = OneUiKit.makeCard(this);

        LinearLayout tileRow = new LinearLayout(this);
        tileRow.setOrientation(LinearLayout.HORIZONTAL);
        tileRow.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 18), OneUiKit.dp(this, 14), OneUiKit.dp(this, 14));
        View[] rOut = new View[1], gOut = new View[1], bOut = new View[1], irOut = new View[1];
        tileRow.addView(makeSquircleTile("Red",   rOut,  v -> { stopMode(); applyLeds(!redOn, greenOn, blueOn, irOn); }));
        tileRow.addView(makeSquircleTile("Green", gOut,  v -> { stopMode(); applyLeds(redOn, !greenOn, blueOn, irOn); }));
        tileRow.addView(makeSquircleTile("Blue",  bOut,  v -> { stopMode(); applyLeds(redOn, greenOn, !blueOn, irOn); }));
        tileRow.addView(makeSquircleTile("IR",    irOut, v -> { stopMode(); applyLeds(redOn, greenOn, blueOn, !irOn); }));
        tileRed = rOut[0]; tileGreen = gOut[0]; tileBlue = bOut[0]; tileIr = irOut[0];
        manualCard.addView(tileRow);

        manualCard.addView(OneUiKit.makeDivider(this));

        TextView turnOffBtn = new TextView(this);
        turnOffBtn.setText("Turn off");
        turnOffBtn.setTextColor(OneUiKit.danger(this));
        turnOffBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        turnOffBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        turnOffBtn.setGravity(Gravity.CENTER);
        turnOffBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        turnOffBtn.setPadding(0, OneUiKit.dp(this, 16), 0, OneUiKit.dp(this, 16));
        turnOffBtn.setBackground(OneUiKit.rippleBottom(this, 26));
        turnOffBtn.setOnClickListener(v -> { stopMode(); applyLeds(false, false, false, false); });
        manualCard.addView(turnOffBtn);

        content.addView(manualCard);

        // === CARD 3: EFFECTS ===
        content.addView(OneUiKit.makeSubheader(this, "Effects"));
        LinearLayout fxCard = OneUiKit.makeCard(this);

        LinearLayout fxRow = new LinearLayout(this);
        fxRow.setOrientation(LinearLayout.HORIZONTAL);
        fxRow.setPadding(OneUiKit.dp(this, 12), OneUiKit.dp(this, 14), OneUiKit.dp(this, 12), OneUiKit.dp(this, 10));

        TextView[] lp = new TextView[1], lrb = new TextView[1], ls = new TextView[1];
        LinearLayout[] pOut = new LinearLayout[1], rbOut = new LinearLayout[1], sOut = new LinearLayout[1];
        fxRow.addView(makeEffectOption("Police",  lp,  pOut,  v -> toggleMode("POLICE")));
        fxRow.addView(makeEffectOption("Rainbow", lrb, rbOut, v -> toggleMode("RAINBOW")));
        fxRow.addView(makeEffectOption("Strobe",  ls,  sOut,  v -> {
            if (!"STROBE".equals(activeMode)) {
                if (redOn || greenOn || blueOn || irOn) {
                    strobeR = redOn; strobeG = greenOn; strobeB = blueOn; strobeIr = irOn;
                } else {
                    strobeR = true; strobeG = true; strobeB = true; strobeIr = false;
                }
            }
            toggleMode("STROBE");
        }));
        lblPolice = lp[0]; lblRainbow = lrb[0]; lblStrobe = ls[0];
        radioPoliceWrap = pOut[0]; radioRainbowWrap = rbOut[0]; radioStrobeWrap = sOut[0];
        fxCard.addView(fxRow);

        fxCard.addView(OneUiKit.makeDivider(this));

        LinearLayout speedBox = new LinearLayout(this);
        speedBox.setOrientation(LinearLayout.VERTICAL);
        speedBox.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 14), OneUiKit.dp(this, 14), OneUiKit.dp(this, 14));

        LinearLayout speedHeader = new LinearLayout(this);
        speedHeader.setOrientation(LinearLayout.HORIZONTAL);
        speedHeader.setPadding(OneUiKit.dp(this, 8), 0, OneUiKit.dp(this, 8), 0);
        TextView speedTitle = new TextView(this);
        speedTitle.setText("Effect speed");
        speedTitle.setTextColor(OneUiKit.textPrimary(this));
        speedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        speedTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        speedValue = new TextView(this);
        speedValue.setText(intervalMs + " ms");
        speedValue.setTextColor(OneUiKit.blue(this));
        speedValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        speedHeader.addView(speedTitle);
        speedHeader.addView(speedValue);
        speedBox.addView(speedHeader);

        SeekBar speedBar = new SeekBar(this);
        speedBar.setMax(750);
        speedBar.setProgress(intervalMs - 50);
        OneUiKit.styleSeekBar(this, speedBar);
        speedBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                intervalMs = 50 + progress;
                speedValue.setText(intervalMs + " ms");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        speedBox.addView(speedBar);
        fxCard.addView(speedBox);

        content.addView(fxCard);

        setContentView(scaffold.root);
    }

    private void toggleMode(String mode) {
        if (mode.equals(activeMode)) {
            stopMode();
            applyLeds(false, false, false, false);
        } else {
            stopMode();
            activeMode = mode;
            stepIndex = 0;
            strobePhase = false;
            handler.post(modeRunnable);
            updateUi();
        }
    }

    private void stopMode() {
        activeMode = "NONE";
        handler.removeCallbacks(modeRunnable);
    }

    private void setSensorState(Sensor sensor, boolean enable) {
        if (sensorManager == null || sensor == null) return;
        if (enable) {
            sensorManager.registerListener(noopListener, sensor, SensorManager.SENSOR_DELAY_FASTEST);
        } else {
            sensorManager.unregisterListener(noopListener, sensor);
        }
    }

    private void applyLeds(boolean r, boolean g, boolean b, boolean ir) {
        if (r != redOn)   { setSensorState(sRed, r);   redOn = r; }
        if (g != greenOn) { setSensorState(sGreen, g); greenOn = g; }
        if (b != blueOn)  { setSensorState(sBlue, b);  blueOn = b; }
        if (ir != irOn)   { setSensorState(sIr, ir);   irOn = ir; }
        updateUi();
    }

    private void updateUi() {
        boolean dark = OneUiKit.isDark(this);
        int ring = dark ? Color.WHITE : OneUiKit.blue(this);

        tileRed.setBackground(OneUiKit.squircle(this,
                redOn ? Color.parseColor("#FF3B30") : (dark ? Color.parseColor("#4A1B1B") : Color.parseColor("#FAD2CF")),
                redOn ? 3 : 0, ring));
        tileGreen.setBackground(OneUiKit.squircle(this,
                greenOn ? Color.parseColor("#34C759") : (dark ? Color.parseColor("#1D4A1F") : Color.parseColor("#CEEAD6")),
                greenOn ? 3 : 0, ring));
        tileBlue.setBackground(OneUiKit.squircle(this,
                blueOn ? OneUiKit.blue(this) : (dark ? Color.parseColor("#18235E") : Color.parseColor("#D2E3FC")),
                blueOn ? 3 : 0, ring));
        tileIr.setBackground(OneUiKit.squircle(this,
                irOn ? Color.parseColor("#AF52DE") : (dark ? Color.parseColor("#3E1B52") : Color.parseColor("#E9D2FD")),
                irOn ? 3 : 0, ring));

        boolean pOn = "POLICE".equals(activeMode);
        boolean rbOn = "RAINBOW".equals(activeMode);
        boolean sOn = "STROBE".equals(activeMode);

        lblPolice.setTextColor(pOn ? OneUiKit.textPrimary(this) : OneUiKit.textSub(this));
        lblRainbow.setTextColor(rbOn ? OneUiKit.textPrimary(this) : OneUiKit.textSub(this));
        lblStrobe.setTextColor(sOn ? OneUiKit.textPrimary(this) : OneUiKit.textSub(this));

        radioPoliceWrap.removeAllViews();
        radioPoliceWrap.addView(OneUiKit.makeRadioCircle(this, pOn));
        radioRainbowWrap.removeAllViews();
        radioRainbowWrap.addView(OneUiKit.makeRadioCircle(this, rbOn));
        radioStrobeWrap.removeAllViews();
        radioStrobeWrap.addView(OneUiKit.makeRadioCircle(this, sOn));

        ManualLedNotifier.update(this, redOn, greenOn, blueOn, irOn, activeMode);
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(turnOffReceiver); } catch (Exception ignored) {}
        stopMode();
        applyLeds(false, false, false, false);
        ManualLedNotifier.clear(this);
        super.onDestroy();
    }
}
