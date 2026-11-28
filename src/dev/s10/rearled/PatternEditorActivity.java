package dev.s10.rearled;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

public class PatternEditorActivity extends Activity {

    private static final int[] DURATIONS_MS = {150, 300, 500, 1000, 1500};
    private static final int REQ_SELECT_APPS = 201;

    private PatternStore.Rule rule;
    private boolean isEditing = false;

    private EditText nameInput, keywordInput;
    private TextView appFilterSub, repeatValue;
    private LinearLayout stepsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String ruleId = getIntent().getStringExtra("rule_id");
        PatternStore.Rule existing = PatternStore.findRuleById(this, ruleId);
        if (existing != null) {
            rule = existing;
            isEditing = true;
        } else {
            rule = new PatternStore.Rule();
            rule.steps.add(new PatternStore.Step("RED", 300));
            rule.steps.add(new PatternStore.Step("OFF", 150));
            rule.steps.add(new PatternStore.Step("BLUE", 300));
        }

        buildUi();
        renderSteps();
    }

    private EditText makeOneUiInput(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setHintTextColor(OneUiKit.textSub(this));
        et.setTextColor(OneUiKit.textPrimary(this));
        et.setSingleLine(true);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        et.setBackgroundColor(Color.TRANSPARENT);
        et.setPadding(OneUiKit.dp(this, 4), OneUiKit.dp(this, 8), OneUiKit.dp(this, 4), OneUiKit.dp(this, 10));
        OneUiKit.applyBlueCursor(this, et);
        return et;
    }

    private View makeInputUnderline(EditText et) {
        View line = new View(this);
        line.setBackgroundColor(OneUiKit.divider(this));
        line.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, OneUiKit.dp(this, 1)));
        et.setOnFocusChangeListener((v, hasFocus) -> {
            line.setBackgroundColor(hasFocus ? OneUiKit.blue(this) : OneUiKit.divider(this));
            line.getLayoutParams().height = OneUiKit.dp(this, hasFocus ? 2 : 1);
            line.requestLayout();
        });
        return line;
    }

    private void buildUi() {
        OneUiKit.CollapsingScaffold scaffold = new OneUiKit.CollapsingScaffold(
                this, isEditing ? "Edit pattern" : "New pattern", true);
        LinearLayout content = scaffold.content;

        // === CARD 1: TRIGGER (Name, Keyword/Caller, App Filter) ===
        content.addView(OneUiKit.makeSubheader(this, "Trigger"));
        LinearLayout trigCard = OneUiKit.makeCard(this);

        LinearLayout inputsBox = new LinearLayout(this);
        inputsBox.setOrientation(LinearLayout.VERTICAL);
        inputsBox.setPadding(OneUiKit.dp(this, 18), OneUiKit.dp(this, 16), OneUiKit.dp(this, 18), OneUiKit.dp(this, 14));

        TextView l1 = new TextView(this);
        l1.setText("Pattern name");
        l1.setTextColor(OneUiKit.textSub(this));
        l1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        l1.setPadding(OneUiKit.dp(this, 4), 0, 0, OneUiKit.dp(this, 6));
        inputsBox.addView(l1);

        nameInput = makeOneUiInput("e.g. Mom calling, VIP Discord", rule.name);
        inputsBox.addView(nameInput);
        inputsBox.addView(makeInputUnderline(nameInput));

        TextView l2 = new TextView(this);
        l2.setText("Match text or caller name (optional)");
        l2.setTextColor(OneUiKit.textSub(this));
        l2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        l2.setPadding(OneUiKit.dp(this, 4), OneUiKit.dp(this, 16), 0, OneUiKit.dp(this, 4));
        inputsBox.addView(l2);

        keywordInput = makeOneUiInput("Leave empty for all notifications", rule.keyword);
        inputsBox.addView(keywordInput);
        inputsBox.addView(makeInputUnderline(keywordInput));

        trigCard.addView(inputsBox);
        trigCard.addView(OneUiKit.makeDivider(this));

        // App filter row
        LinearLayout appRow = new LinearLayout(this);
        appRow.setOrientation(LinearLayout.HORIZONTAL);
        appRow.setGravity(Gravity.CENTER_VERTICAL);
        appRow.setBackground(OneUiKit.rippleBottom(this, 26));
        appRow.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 15), OneUiKit.dp(this, 20), OneUiKit.dp(this, 15));

        LinearLayout appTextCol = new LinearLayout(this);
        appTextCol.setOrientation(LinearLayout.VERTICAL);
        appTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView at = new TextView(this);
        at.setText("App");
        at.setTextColor(OneUiKit.textPrimary(this));
        at.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        appTextCol.addView(at);

        appFilterSub = new TextView(this);
        appFilterSub.setText(rule.appLabel);
        appFilterSub.setTextColor(OneUiKit.blue(this));
        appFilterSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        appFilterSub.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
        appTextCol.addView(appFilterSub);
        appRow.addView(appTextCol);

        TextView chev = new TextView(this);
        chev.setText("›");
        chev.setTextColor(OneUiKit.textSub(this));
        chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        appRow.addView(chev);

        appRow.setOnClickListener(v -> showQuickAppPicker());
        trigCard.addView(appRow);
        trigCard.addView(OneUiKit.makeDivider(this));

        // Bypass DND & Quiet hours row
        LinearLayout bypassRow = new LinearLayout(this);
        bypassRow.setOrientation(LinearLayout.HORIZONTAL);
        bypassRow.setGravity(Gravity.CENTER_VERTICAL);
        bypassRow.setBackground(OneUiKit.rippleBottom(this, 26));
        bypassRow.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 14), OneUiKit.dp(this, 18), OneUiKit.dp(this, 14));

        LinearLayout bpCol = new LinearLayout(this);
        bpCol.setOrientation(LinearLayout.VERTICAL);
        bpCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView bpTitle = new TextView(this);
        bpTitle.setText("Bypass DND & Quiet hours");
        bpTitle.setTextColor(OneUiKit.textPrimary(this));
        bpTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        bpCol.addView(bpTitle);

        TextView bpSub = new TextView(this);
        bpSub.setText("Still light up for VIP / urgent alerts");
        bpSub.setTextColor(OneUiKit.textSub(this));
        bpSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        bpSub.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
        bpCol.addView(bpSub);
        bypassRow.addView(bpCol);

        OneUiKit.OneUiSwitch swBypass = new OneUiKit.OneUiSwitch(this);
        swBypass.setChecked(rule.bypassDnd);
        swBypass.setOnCheckedChangeListener((sw, on) -> rule.bypassDnd = on);
        bypassRow.addView(swBypass);
        bypassRow.setOnClickListener(v -> swBypass.toggle());
        trigCard.addView(bypassRow);

        content.addView(trigCard);

        // === CARD 2: PATTERN STEPS ===
        content.addView(OneUiKit.makeSubheader(this, "LED sequence"));
        LinearLayout seqCard = OneUiKit.makeCard(this);

        stepsContainer = new LinearLayout(this);
        stepsContainer.setOrientation(LinearLayout.VERTICAL);
        seqCard.addView(stepsContainer);

        TextView addStepBtn = OneUiKit.makeOneUiPillButton(this, "+ Add step", v -> {
            if (rule.steps.size() >= 12) {
                Toast.makeText(this, "Max 12 steps per pattern", Toast.LENGTH_SHORT).show();
                return;
            }
            rule.steps.add(new PatternStore.Step("GREEN", 300));
            renderSteps();
        });
        seqCard.addView(addStepBtn);

        seqCard.addView(OneUiKit.makeDivider(this));

        // Repeat count slider
        LinearLayout repBox = new LinearLayout(this);
        repBox.setOrientation(LinearLayout.VERTICAL);
        repBox.setPadding(OneUiKit.dp(this, 14), OneUiKit.dp(this, 12), OneUiKit.dp(this, 14), OneUiKit.dp(this, 12));
        LinearLayout rh = new LinearLayout(this);
        rh.setPadding(OneUiKit.dp(this, 8), 0, OneUiKit.dp(this, 8), 0);
        TextView rt = new TextView(this);
        rt.setText("Repeat pattern");
        rt.setTextColor(OneUiKit.textPrimary(this));
        rt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        rt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        repeatValue = new TextView(this);
        repeatValue.setText(rule.repeatCount + "x");
        repeatValue.setTextColor(OneUiKit.blue(this));
        repeatValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        rh.addView(rt); rh.addView(repeatValue);
        repBox.addView(rh);

        SeekBar repBar = new SeekBar(this);
        repBar.setMax(4);
        repBar.setProgress(rule.repeatCount - 1);
        OneUiKit.styleSeekBar(this, repBar);
        repBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                rule.repeatCount = p + 1;
                repeatValue.setText(rule.repeatCount + "x");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        repBox.addView(repBar);
        seqCard.addView(repBox);

        TextView testBtn = OneUiKit.makeOneUiPillButton(this, "Test pattern", v -> {
            if (rule.steps.isEmpty()) return;
            Toast.makeText(this, "Playing pattern (" + rule.repeatCount + "x)", Toast.LENGTH_SHORT).show();
            LedController.playPattern(this, rule.steps, rule.repeatCount);
        });
        seqCard.addView(testBtn);

        content.addView(seqCard);

        // === ONE UI PINNED BOTTOM ACTION BAR (Cancel/Delete  |  Save — anchored to bottom edge!) ===
        LinearLayout outerRoot = new LinearLayout(this);
        outerRoot.setOrientation(LinearLayout.VERTICAL);
        outerRoot.setBackgroundColor(OneUiKit.bg(this));
        outerRoot.addView(scaffold.root, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout actionBar = new LinearLayout(this);
        actionBar.setOrientation(LinearLayout.HORIZONTAL);
        actionBar.setGravity(Gravity.CENTER);
        actionBar.setBackgroundColor(OneUiKit.bg(this));
        actionBar.setPadding(OneUiKit.dp(this, 12), OneUiKit.dp(this, 6), OneUiKit.dp(this, 12), OneUiKit.dp(this, 12));

        TextView leftAction = new TextView(this);
        leftAction.setText(isEditing ? "Delete" : "Cancel");
        leftAction.setTextColor(isEditing ? OneUiKit.danger(this) : OneUiKit.textPrimary(this));
        leftAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        leftAction.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        leftAction.setGravity(Gravity.CENTER);
        leftAction.setPadding(0, OneUiKit.dp(this, 14), 0, OneUiKit.dp(this, 14));
        leftAction.setBackground(OneUiKit.ripple(this, null, 22));
        leftAction.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        leftAction.setOnClickListener(v -> {
            if (isEditing) PatternStore.deleteRule(this, rule.id);
            finish();
        });
        actionBar.addView(leftAction);

        TextView saveBtn = new TextView(this);
        saveBtn.setText("Save");
        saveBtn.setTextColor(OneUiKit.textPrimary(this));
        saveBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        saveBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setPadding(0, OneUiKit.dp(this, 14), 0, OneUiKit.dp(this, 14));
        saveBtn.setBackground(OneUiKit.ripple(this, null, 22));
        saveBtn.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        saveBtn.setOnClickListener(v -> saveAndFinish());
        actionBar.addView(saveBtn);

        outerRoot.addView(actionBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(outerRoot);
    }

    private void renderSteps() {
        stepsContainer.removeAllViews();
        for (int i = 0; i < rule.steps.size(); i++) {
            final int idx = i;
            final PatternStore.Step st = rule.steps.get(i);
            if (i > 0) stepsContainer.addView(OneUiKit.makeDivider(this));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(OneUiKit.dp(this, 18), OneUiKit.dp(this, 11), OneUiKit.dp(this, 14), OneUiKit.dp(this, 11));

            View swatch = new View(this);
            int fill = "OFF".equals(st.color) ? OneUiKit.pillOff(this) : LedController.colorToUiHex(st.color);
            swatch.setBackground(OneUiKit.squircle(this, fill, 0, 0));
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(OneUiKit.dp(this, 36), OneUiKit.dp(this, 36));
            swLp.setMargins(0, 0, OneUiKit.dp(this, 14), 0);
            swatch.setLayoutParams(swLp);
            row.addView(swatch);

            TextView colLabel = new TextView(this);
            colLabel.setText("Step " + (i + 1) + "  •  " + LedController.colorDisplayName(st.color));
            colLabel.setTextColor(OneUiKit.textPrimary(this));
            colLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            colLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(colLabel);

            View.OnClickListener pickColor = v -> OneUiKit.showColorSwatchDialog(
                    this, "Step " + (idx + 1) + " color", st.color, chosen -> {
                        st.color = chosen;
                        renderSteps();
                    });
            swatch.setOnClickListener(pickColor);
            colLabel.setOnClickListener(pickColor);

            // Tap duration pill to cycle: 150ms -> 300ms -> 500ms -> 1.0s -> 1.5s
            TextView durPill = new TextView(this);
            durPill.setText(formatMs(st.durationMs));
            durPill.setTextColor(OneUiKit.textPrimary(this));
            durPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            durPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            durPill.setGravity(Gravity.CENTER);
            durPill.setPadding(OneUiKit.dp(this, 12), OneUiKit.dp(this, 7), OneUiKit.dp(this, 12), OneUiKit.dp(this, 7));
            durPill.setBackground(OneUiKit.ripple(this, OneUiKit.rounded(this, OneUiKit.pillOff(this), 14, 0, 0), 14));
            durPill.setOnClickListener(v -> {
                st.durationMs = nextDuration(st.durationMs);
                durPill.setText(formatMs(st.durationMs));
            });
            row.addView(durPill);

            if (rule.steps.size() > 1) {
                TextView rm = new TextView(this);
                rm.setText("✕");
                rm.setTextColor(OneUiKit.textSub(this));
                rm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                rm.setGravity(Gravity.CENTER);
                rm.setBackground(OneUiKit.rippleCircle(this));
                int xSz = OneUiKit.dp(this, 36);
                LinearLayout.LayoutParams xLp = new LinearLayout.LayoutParams(xSz, xSz);
                xLp.setMargins(OneUiKit.dp(this, 6), 0, 0, 0);
                rm.setLayoutParams(xLp);
                rm.setOnClickListener(v -> {
                    rule.steps.remove(idx);
                    renderSteps();
                });
                row.addView(rm);
            }

            stepsContainer.addView(row);
        }
    }

    private String formatMs(int ms) {
        if (ms >= 1000) return String.format(Locale.US, "%.1f s", ms / 1000f);
        return ms + " ms";
    }

    private int nextDuration(int cur) {
        for (int i = 0; i < DURATIONS_MS.length; i++) {
            if (DURATIONS_MS[i] == cur) return DURATIONS_MS[(i + 1) % DURATIONS_MS.length];
        }
        return DURATIONS_MS[1];
    }

    private void showQuickAppPicker() {
        Intent it = new Intent(this, SelectAppsActivity.class);
        it.putStringArrayListExtra("selected_pkgs", new ArrayList<>(rule.packages));
        startActivityForResult(it, REQ_SELECT_APPS);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SELECT_APPS && resultCode == RESULT_OK && data != null) {
            ArrayList<String> pkgs = data.getStringArrayListExtra("selected_pkgs");
            String label = data.getStringExtra("selected_label");
            rule.packages = pkgs != null ? pkgs : new ArrayList<>();
            rule.appLabel = (label != null && !label.isEmpty()) ? label : "All apps";
            appFilterSub.setText(rule.appLabel);
        }
    }

    private void saveAndFinish() {
        String kw = keywordInput.getText().toString().trim();
        String nm = nameInput.getText().toString().trim();
        rule.name = nm.isEmpty() ? (!kw.isEmpty() ? kw : rule.appLabel) : nm;
        rule.keyword = kw;
        PatternStore.upsertRule(this, rule);
        finish();
    }
}
