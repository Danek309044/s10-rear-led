package dev.s10.rearled;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * Global One UI 4.1 Settings page:
 * - Automatic lighting rules (Screen off only, Face down only, Respect DND, Quiet hours)
 * - Notification access status
 * - Export / Import JSON backup
 */
public class SettingsActivity extends Activity {

    private static final int REQ_EXPORT = 301;
    private static final int REQ_IMPORT = 302;

    private SharedPreferences prefs;
    private TextView accessSub, quietStartVal, quietEndVal;
    private LinearLayout quietStartRow, quietEndRow;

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
        refreshAccess();
    }

    private boolean isNotifListenerEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName cn = new ComponentName(this, NotifLedService.class);
        return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString());
    }

    private void refreshAccess() {
        if (accessSub == null) return;
        if (isNotifListenerEnabled()) {
            accessSub.setText("Allowed");
            accessSub.setTextColor(OneUiKit.blue(this));
        } else {
            accessSub.setText("Not allowed • Tap to enable");
            accessSub.setTextColor(OneUiKit.danger(this));
        }
    }

    private String formatTime(int mins) {
        int h = (mins / 60) % 24;
        int m = mins % 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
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
        OneUiKit.CollapsingScaffold scaffold = new OneUiKit.CollapsingScaffold(this, "Settings", true);
        LinearLayout content = scaffold.content;

        // === CARD 1: AUTOMATIC LIGHTING RULES ===
        content.addView(OneUiKit.makeSubheader(this, "Automatic lighting rules"));
        LinearLayout rulesCard = OneUiKit.makeCard(this);

        OneUiKit.OneUiSwitch swScreenOff = new OneUiKit.OneUiSwitch(this);
        swScreenOff.setChecked(prefs.getBoolean(LedController.KEY_SCREEN_OFF_ONLY, true));
        swScreenOff.setOnCheckedChangeListener((sw, on) ->
                prefs.edit().putBoolean(LedController.KEY_SCREEN_OFF_ONLY, on).apply());
        rulesCard.addView(makeRow("Only when screen is off", "Don't light up while using your phone", swScreenOff,
                v -> swScreenOff.toggle()));
        rulesCard.addView(OneUiKit.makeDivider(this));

        OneUiKit.OneUiSwitch swFaceDown = new OneUiKit.OneUiSwitch(this);
        swFaceDown.setChecked(prefs.getBoolean(LedController.KEY_FACE_DOWN_ONLY, false));
        swFaceDown.setOnCheckedChangeListener((sw, on) ->
                prefs.edit().putBoolean(LedController.KEY_FACE_DOWN_ONLY, on).apply());
        rulesCard.addView(makeRow("Only when face down", "Only light up when screen is facing down", swFaceDown,
                v -> swFaceDown.toggle()));
        rulesCard.addView(OneUiKit.makeDivider(this));

        OneUiKit.OneUiSwitch swDnd = new OneUiKit.OneUiSwitch(this);
        swDnd.setChecked(prefs.getBoolean(LedController.KEY_RESPECT_DND, true));
        swDnd.setOnCheckedChangeListener((sw, on) ->
                prefs.edit().putBoolean(LedController.KEY_RESPECT_DND, on).apply());
        rulesCard.addView(makeRow("Respect Do Not Disturb", "Pause LED while Do Not Disturb is active", swDnd,
                v -> swDnd.toggle()));
        rulesCard.addView(OneUiKit.makeDivider(this));

        // Quiet hours toggle + Start/End time pickers
        boolean quietOn = prefs.getBoolean(LedController.KEY_QUIET_HOURS_ENABLED, false);
        OneUiKit.OneUiSwitch swQuiet = new OneUiKit.OneUiSwitch(this);
        swQuiet.setChecked(quietOn);
        swQuiet.setOnCheckedChangeListener((sw, on) -> {
            prefs.edit().putBoolean(LedController.KEY_QUIET_HOURS_ENABLED, on).apply();
            updateQuietRowsEnabled(on);
        });
        rulesCard.addView(makeRow("Quiet hours", "Pause automatic LED during scheduled hours", swQuiet,
                v -> swQuiet.toggle()));
        rulesCard.addView(OneUiKit.makeDivider(this));

        int startMin = prefs.getInt(LedController.KEY_QUIET_START_MIN, 23 * 60);
        int endMin = prefs.getInt(LedController.KEY_QUIET_END_MIN, 7 * 60);

        quietStartVal = new TextView(this);
        quietStartVal.setText(formatTime(startMin));
        quietStartVal.setTextColor(OneUiKit.blue(this));
        quietStartVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        quietStartRow = makeRow("Start time", null, quietStartVal, v -> pickTime(true));
        rulesCard.addView(quietStartRow);
        rulesCard.addView(OneUiKit.makeDivider(this));

        quietEndVal = new TextView(this);
        quietEndVal.setText(formatTime(endMin));
        quietEndVal.setTextColor(OneUiKit.blue(this));
        quietEndVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        quietEndRow = makeRow("End time", null, quietEndVal, v -> pickTime(false));
        rulesCard.addView(quietEndRow);

        updateQuietRowsEnabled(quietOn);
        content.addView(rulesCard);

        // === CARD 2: PERMISSIONS ===
        content.addView(OneUiKit.makeSubheader(this, "Permissions"));
        LinearLayout permCard = OneUiKit.makeCard(this);
        LinearLayout accessRow = makeRow("Notification access", "Checking...", null,
                v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        accessSub = accessRow.findViewWithTag("sub");
        permCard.addView(accessRow);
        content.addView(permCard);

        // === CARD 3: BACKUP AND RESTORE ===
        content.addView(OneUiKit.makeSubheader(this, "Backup and restore"));
        LinearLayout backupCard = OneUiKit.makeCard(this);

        TextView c1 = new TextView(this);
        c1.setText("›"); c1.setTextColor(OneUiKit.textSub(this)); c1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        backupCard.addView(makeRow("Export settings", "Save app colors & custom patterns to JSON", c1, v -> startExport()));
        backupCard.addView(OneUiKit.makeDivider(this));

        TextView c2 = new TextView(this);
        c2.setText("›"); c2.setTextColor(OneUiKit.textSub(this)); c2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        backupCard.addView(makeRow("Import settings", "Restore from a saved JSON backup", c2, v -> startImport()));

        content.addView(backupCard);

        setContentView(scaffold.root);
        refreshAccess();
    }

    private void updateQuietRowsEnabled(boolean enabled) {
        quietStartRow.setEnabled(enabled);
        quietEndRow.setEnabled(enabled);
        quietStartRow.setAlpha(enabled ? 1.0f : 0.38f);
        quietEndRow.setAlpha(enabled ? 1.0f : 0.38f);
    }

    private void pickTime(boolean isStart) {
        if (!prefs.getBoolean(LedController.KEY_QUIET_HOURS_ENABLED, false)) return;
        String key = isStart ? LedController.KEY_QUIET_START_MIN : LedController.KEY_QUIET_END_MIN;
        int cur = prefs.getInt(key, isStart ? 23 * 60 : 7 * 60);
        int theme = OneUiKit.isDark(this)
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        new TimePickerDialog(this, theme, (view, hourOfDay, minute) -> {
            int total = hourOfDay * 60 + minute;
            prefs.edit().putInt(key, total).apply();
            if (isStart) quietStartVal.setText(formatTime(total));
            else quietEndVal.setText(formatTime(total));
        }, cur / 60, cur % 60, true).show();
    }

    private void startExport() {
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/json");
        it.putExtra(Intent.EXTRA_TITLE, "rear-led-backup.json");
        startActivityForResult(it, REQ_EXPORT);
    }

    private void startImport() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/json");
        startActivityForResult(it, REQ_IMPORT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (requestCode == REQ_EXPORT) {
            try {
                JSONObject root = new JSONObject();
                Map<String, ?> all = prefs.getAll();
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    root.put(e.getKey(), e.getValue());
                }
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        os.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                    }
                }
                Toast.makeText(this, "Settings exported!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_IMPORT) {
            try {
                StringBuilder sb = new StringBuilder();
                try (InputStream is = getContentResolver().openInputStream(uri);
                     BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                }
                JSONObject root = new JSONObject(sb.toString());
                SharedPreferences.Editor ed = prefs.edit();
                ed.clear();
                Iterator<String> keys = root.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    Object v = root.get(k);
                    if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
                    else if (v instanceof Integer) ed.putInt(k, (Integer) v);
                    else if (v instanceof Long) ed.putLong(k, (Long) v);
                    else if (v instanceof String) ed.putString(k, (String) v);
                }
                ed.apply();
                Toast.makeText(this, "Settings restored!", Toast.LENGTH_SHORT).show();
                recreate();
            } catch (Exception e) {
                Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }
}
