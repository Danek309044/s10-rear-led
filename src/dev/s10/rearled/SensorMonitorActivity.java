package dev.s10.rearled;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One UI 4.1 MAX86915 Sensor Monitor:
 * - Heart Rate (BPM) via TYPE_HEART_RATE (21)
 * - Blood Oxygen (SpO2 %) estimated via optical Red + IR ratio-of-ratios (PPG)
 * - Live Raw Optical Channels (Red, Green, Blue, IR)
 */
public class SensorMonitorActivity extends Activity implements SensorEventListener {

    private SensorManager sensorManager;
    private Sensor sHr, sRed, sGreen, sBlue, sIr;

    private TextView bpmVal, bpmSub, hrBtn;
    private TextView spo2Val, spo2Sub, spo2Btn;
    private TextView valRed, valGreen, valBlue, valIr, rawBtn;

    private String mode = "NONE"; // NONE, HR, SPO2, RAW
    private final List<Float> redSamples = new ArrayList<>();
    private final List<Float> irSamples = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            sHr    = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE);
            sRed   = sensorManager.getDefaultSensor(LedController.SENSOR_RED);
            sGreen = sensorManager.getDefaultSensor(LedController.SENSOR_GREEN);
            sBlue  = sensorManager.getDefaultSensor(LedController.SENSOR_BLUE);
            sIr    = sensorManager.getDefaultSensor(LedController.SENSOR_IR);
        }

        buildUi();
    }

    private void buildUi() {
        OneUiKit.CollapsingScaffold scaffold = new OneUiKit.CollapsingScaffold(this, "Sensor monitor", true);
        LinearLayout content = scaffold.content;

        // === CARD 1: HEART RATE (One UI Settings style) ===
        content.addView(OneUiKit.makeSubheader(this, "Heart rate"));
        LinearLayout hrCard = OneUiKit.makeCard(this);

        TextView[] outBpmVal = new TextView[1], outBpmSub = new TextView[1];
        hrCard.addView(makeMetricRow("Heart rate", "Place finger gently on rear sensor", "-- BPM", outBpmVal, outBpmSub));
        bpmVal = outBpmVal[0];
        bpmSub = outBpmSub[0];

        hrBtn = OneUiKit.makeOneUiPillButton(this, "Measure BPM", v -> {
            if ("HR".equals(mode)) stopAll();
            else startHr();
        });
        hrCard.addView(hrBtn);
        content.addView(hrCard);

        // === CARD 2: BLOOD OXYGEN SpO2 ===
        content.addView(OneUiKit.makeSubheader(this, "Blood oxygen"));
        LinearLayout spo2Card = OneUiKit.makeCard(this);

        TextView[] outSpo2Val = new TextView[1], outSpo2Sub = new TextView[1];
        spo2Card.addView(makeMetricRow("SpO₂ estimate", "Optical Red + IR • Not for medical use", "-- %", outSpo2Val, outSpo2Sub));
        spo2Val = outSpo2Val[0];
        spo2Sub = outSpo2Sub[0];

        spo2Btn = OneUiKit.makeOneUiPillButton(this, "Measure SpO₂", v -> {
            if ("SPO2".equals(mode)) stopAll();
            else startSpo2();
        });
        spo2Card.addView(spo2Btn);
        content.addView(spo2Card);

        // === CARD 3: RAW OPTICAL CHANNELS ===
        content.addView(OneUiKit.makeSubheader(this, "MAX86915 optical channels"));
        LinearLayout rawCard = OneUiKit.makeCard(this);

        TextView[] outR = new TextView[1], outG = new TextView[1], outB = new TextView[1], outIr = new TextView[1];
        rawCard.addView(makeSimpleRow("Red (65572)",   outR));
        rawCard.addView(OneUiKit.makeDivider(this));
        rawCard.addView(makeSimpleRow("Green (65573)", outG));
        rawCard.addView(OneUiKit.makeDivider(this));
        rawCard.addView(makeSimpleRow("Blue (65574)",  outB));
        rawCard.addView(OneUiKit.makeDivider(this));
        rawCard.addView(makeSimpleRow("IR (65571)",    outIr));
        valRed = outR[0]; valGreen = outG[0]; valBlue = outB[0]; valIr = outIr[0];

        rawBtn = OneUiKit.makeOneUiPillButton(this, "Start raw scan", v -> {
            if ("RAW".equals(mode)) stopAll();
            else startRaw();
        });
        rawCard.addView(rawBtn);
        content.addView(rawCard);

        setContentView(scaffold.root);
    }

    private LinearLayout makeMetricRow(String title, String sub, String initialVal, TextView[] outVal, TextView[] outSub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 16), OneUiKit.dp(this, 22), OneUiKit.dp(this, 16));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(OneUiKit.textPrimary(this));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        textCol.addView(t);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(OneUiKit.textSub(this));
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        s.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
        outSub[0] = s;
        textCol.addView(s);
        row.addView(textCol);

        TextView val = new TextView(this);
        val.setText(initialVal);
        val.setTextColor(OneUiKit.textPrimary(this));
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        val.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        val.setPadding(OneUiKit.dp(this, 12), 0, 0, 0);
        outVal[0] = val;
        row.addView(val);

        return row;
    }

    private LinearLayout makeSimpleRow(String label, TextView[] outVal) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 14), OneUiKit.dp(this, 22), OneUiKit.dp(this, 14));

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(OneUiKit.textPrimary(this));
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(lbl);

        TextView val = new TextView(this);
        val.setText("--");
        val.setTextColor(OneUiKit.textSub(this));
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        val.setTypeface(Typeface.MONOSPACE);
        outVal[0] = val;
        row.addView(val);

        return row;
    }

    private TextView makeCardActionBtn(String text, android.view.View.OnClickListener click) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(OneUiKit.textPrimary(this));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER);
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        btn.setPadding(0, OneUiKit.dp(this, 15), 0, OneUiKit.dp(this, 15));
        btn.setBackground(OneUiKit.rippleBottom(this, 26));
        btn.setOnClickListener(click);
        return btn;
    }

    private void startHr() {
        stopAll();
        if (sensorManager == null || sHr == null) {
            bpmSub.setText("Heart rate sensor unavailable");
            return;
        }
        mode = "HR";
        sensorManager.registerListener(this, sHr, SensorManager.SENSOR_DELAY_NORMAL);
        hrBtn.setText("Stop");
        hrBtn.setTextColor(OneUiKit.danger(this));
        bpmSub.setText("Hold still with finger covering sensor...");
    }

    private void startSpo2() {
        stopAll();
        if (sensorManager == null || sRed == null || sIr == null) {
            spo2Sub.setText("Red/IR sensors unavailable");
            return;
        }
        mode = "SPO2";
        redSamples.clear();
        irSamples.clear();
        sensorManager.registerListener(this, sRed, SensorManager.SENSOR_DELAY_GAME);
        sensorManager.registerListener(this, sIr, SensorManager.SENSOR_DELAY_GAME);
        spo2Btn.setText("Stop");
        spo2Btn.setTextColor(OneUiKit.danger(this));
        spo2Sub.setText("Keep finger steady on rear sensor...");
    }

    private void startRaw() {
        stopAll();
        if (sensorManager == null) return;
        mode = "RAW";
        if (sRed != null)   sensorManager.registerListener(this, sRed, SensorManager.SENSOR_DELAY_UI);
        if (sGreen != null) sensorManager.registerListener(this, sGreen, SensorManager.SENSOR_DELAY_UI);
        if (sBlue != null)  sensorManager.registerListener(this, sBlue, SensorManager.SENSOR_DELAY_UI);
        if (sIr != null)    sensorManager.registerListener(this, sIr, SensorManager.SENSOR_DELAY_UI);
        rawBtn.setText("Stop");
        rawBtn.setTextColor(OneUiKit.danger(this));
    }

    private void stopAll() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        mode = "NONE";
        if (hrBtn != null)   { hrBtn.setText("Measure BPM");    hrBtn.setTextColor(OneUiKit.textPrimary(this)); }
        if (spo2Btn != null) { spo2Btn.setText("Measure SpO₂"); spo2Btn.setTextColor(OneUiKit.textPrimary(this)); }
        if (rawBtn != null)  { rawBtn.setText("Start raw scan"); rawBtn.setTextColor(OneUiKit.textPrimary(this)); }
    }

    private void computeSpo2() {
        int n = Math.min(redSamples.size(), irSamples.size());
        if (n < 40) return;

        double sumR = 0, sumI = 0;
        for (int i = 0; i < n; i++) {
            sumR += redSamples.get(i);
            sumI += irSamples.get(i);
        }
        double meanR = sumR / n;
        double meanI = sumI / n;
        if (meanR < 1000 || meanI < 1000) {
            spo2Val.setText("-- %");
            spo2Sub.setText("Place finger firmly over rear sensor");
            return;
        }

        double varR = 0, varI = 0;
        for (int i = 0; i < n; i++) {
            double dr = redSamples.get(i) - meanR;
            double di = irSamples.get(i) - meanI;
            varR += dr * dr;
            varI += di * di;
        }
        double acR = Math.sqrt(varR / n);
        double acI = Math.sqrt(varI / n);
        if (acI < 1e-3) return;

        double ratio = (acR / meanR) / (acI / meanI);
        // Standard empirical optical pulse-oximetry curve (MAX86915)
        double spo2 = 110.0 - 25.0 * ratio;
        int pct = (int) Math.round(Math.max(70.0, Math.min(100.0, spo2)));
        spo2Val.setText(pct + " %");
        spo2Sub.setText("Estimated SpO₂ • Not for medical use");
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.values == null || event.values.length == 0) return;
        int type = event.sensor.getType();
        float v0 = event.values[0];

        if ("HR".equals(mode) && type == Sensor.TYPE_HEART_RATE) {
            if (v0 > 0) {
                bpmVal.setText(Math.round(v0) + " BPM");
                bpmSub.setText("Live optical pulse detected");
            } else {
                bpmSub.setText("Reading... keep finger steady on sensor");
            }
        } else if ("SPO2".equals(mode)) {
            if (type == LedController.SENSOR_RED) {
                redSamples.add(v0);
                if (redSamples.size() > 80) redSamples.remove(0);
            } else if (type == LedController.SENSOR_IR) {
                irSamples.add(v0);
                if (irSamples.size() > 80) irSamples.remove(0);
            }
            if (redSamples.size() >= 40 && irSamples.size() >= 40) {
                computeSpo2();
            }
        } else if ("RAW".equals(mode)) {
            if (type == LedController.SENSOR_RED)        valRed.setText(String.format(Locale.US, "%.0f", v0));
            else if (type == LedController.SENSOR_GREEN) valGreen.setText(String.format(Locale.US, "%.0f", v0));
            else if (type == LedController.SENSOR_BLUE)  valBlue.setText(String.format(Locale.US, "%.0f", v0));
            else if (type == LedController.SENSOR_IR)    valIr.setText(String.format(Locale.US, "%.0f", v0));
        }
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onPause() {
        stopAll();
        super.onPause();
    }
}
