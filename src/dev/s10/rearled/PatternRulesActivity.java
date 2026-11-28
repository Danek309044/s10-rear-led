package dev.s10.rearled;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Custom Patterns list with One UI 4.1 Long-Press Multi-Select Delete (just like Samsung Modes & Routines!).
 */
public class PatternRulesActivity extends Activity {

    private OneUiKit.CollapsingScaffold scaffold;
    private LinearLayout rulesCard;
    private LinearLayout selectToolbar;
    private TextView selectCountTv;
    private ImageView selectAllIcon;
    private LinearLayout bottomDeleteBar;

    private boolean selectionMode = false;
    private final Set<String> selectedIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        exitSelectionMode();
        renderRules();
    }

    private void buildUi() {
        scaffold = new OneUiKit.CollapsingScaffold(this, "Custom patterns", true);

        TextView addBtn = new TextView(this);
        addBtn.setText("+");
        addBtn.setTextColor(OneUiKit.textPrimary(this));
        addBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setBackground(OneUiKit.rippleCircle(this));
        int sz = OneUiKit.dp(this, 44);
        addBtn.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        addBtn.setOnClickListener(v -> startActivity(new Intent(this, PatternEditorActivity.class)));
        scaffold.rightSlot.addView(addBtn);

        rulesCard = OneUiKit.makeCard(this);
        scaffold.content.addView(rulesCard);

        // === SELECTION MODE TOP BAR ("All" circle + "Selected: N") ===
        selectToolbar = new LinearLayout(this);
        selectToolbar.setOrientation(LinearLayout.HORIZONTAL);
        selectToolbar.setGravity(Gravity.CENTER_VERTICAL);
        selectToolbar.setBackgroundColor(OneUiKit.bg(this));
        selectToolbar.setPadding(OneUiKit.dp(this, 18), OneUiKit.dp(this, 6), OneUiKit.dp(this, 18), OneUiKit.dp(this, 6));
        selectToolbar.setVisibility(View.GONE);

        LinearLayout allCol = new LinearLayout(this);
        allCol.setOrientation(LinearLayout.VERTICAL);
        allCol.setGravity(Gravity.CENTER_HORIZONTAL);
        allCol.setPadding(OneUiKit.dp(this, 4), 0, OneUiKit.dp(this, 14), 0);

        selectAllIcon = new ImageView(this);
        int cbSz = OneUiKit.dp(this, 22);
        int cbPad = OneUiKit.dp(this, 4);
        selectAllIcon.setLayoutParams(new LinearLayout.LayoutParams(cbSz, cbSz));
        selectAllIcon.setPadding(cbPad, cbPad, cbPad, cbPad);
        allCol.addView(selectAllIcon);

        TextView allLbl = new TextView(this);
        allLbl.setText("All");
        allLbl.setTextColor(OneUiKit.textSub(this));
        allLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        allLbl.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
        allCol.addView(allLbl);

        allCol.setOnClickListener(v -> toggleSelectAll());
        selectToolbar.addView(allCol);

        selectCountTv = new TextView(this);
        selectCountTv.setTextColor(OneUiKit.textPrimary(this));
        selectCountTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        selectCountTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        selectToolbar.addView(selectCountTv);

        scaffold.root.addView(selectToolbar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, OneUiKit.dp(this, 56), Gravity.TOP));

        // === SELECTION MODE BOTTOM DELETE BAR (Trash icon + "Delete", just like Samsung Routines!) ===
        bottomDeleteBar = new LinearLayout(this);
        bottomDeleteBar.setOrientation(LinearLayout.VERTICAL);
        bottomDeleteBar.setGravity(Gravity.CENTER);
        bottomDeleteBar.setBackgroundColor(OneUiKit.bg(this));
        bottomDeleteBar.setPadding(0, OneUiKit.dp(this, 10), 0, OneUiKit.dp(this, 14));
        bottomDeleteBar.setVisibility(View.GONE);

        LinearLayout delBtnCol = new LinearLayout(this);
        delBtnCol.setOrientation(LinearLayout.VERTICAL);
        delBtnCol.setGravity(Gravity.CENTER_HORIZONTAL);
        delBtnCol.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        delBtnCol.setBackground(OneUiKit.ripple(this, null, 18));
        delBtnCol.setPadding(OneUiKit.dp(this, 28), OneUiKit.dp(this, 8), OneUiKit.dp(this, 28), OneUiKit.dp(this, 8));

        ImageView trashIv = new ImageView(this);
        trashIv.setImageResource(R.drawable.ic_trash);
        trashIv.setColorFilter(OneUiKit.danger(this));
        int tSz = OneUiKit.dp(this, 24);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(tSz, tSz);
        tLp.gravity = Gravity.CENTER_HORIZONTAL;
        trashIv.setLayoutParams(tLp);
        delBtnCol.addView(trashIv);

        TextView delLbl = new TextView(this);
        delLbl.setText("Delete");
        delLbl.setTextColor(OneUiKit.danger(this));
        delLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        delLbl.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.gravity = Gravity.CENTER_HORIZONTAL;
        delLbl.setLayoutParams(dLp);
        delLbl.setPadding(0, OneUiKit.dp(this, 4), 0, 0);
        delBtnCol.addView(delLbl);

        delBtnCol.setOnClickListener(v -> {
            for (String id : selectedIds) PatternStore.deleteRule(this, id);
            exitSelectionMode();
            renderRules();
        });
        bottomDeleteBar.addView(delBtnCol);

        scaffold.root.addView(bottomDeleteBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        setContentView(scaffold.root);
    }

    private void enterSelectionMode(String firstId) {
        selectionMode = true;
        selectedIds.clear();
        selectedIds.add(firstId);
        scaffold.toolbar.setVisibility(View.GONE);
        selectToolbar.setVisibility(View.VISIBLE);
        bottomDeleteBar.setVisibility(View.VISIBLE);
        updateSelectionHeader();
        renderRules();
    }

    private void exitSelectionMode() {
        selectionMode = false;
        selectedIds.clear();
        if (scaffold != null) scaffold.toolbar.setVisibility(View.VISIBLE);
        if (selectToolbar != null) selectToolbar.setVisibility(View.GONE);
        if (bottomDeleteBar != null) bottomDeleteBar.setVisibility(View.GONE);
    }

    private void toggleSelectAll() {
        List<PatternStore.Rule> rules = PatternStore.loadRules(this);
        if (selectedIds.size() == rules.size()) {
            selectedIds.clear();
        } else {
            selectedIds.clear();
            for (PatternStore.Rule r : rules) selectedIds.add(r.id);
        }
        updateSelectionHeader();
        renderRules();
    }

    private void updateSelectionHeader() {
        List<PatternStore.Rule> rules = PatternStore.loadRules(this);
        selectCountTv.setText("Selected: " + selectedIds.size());
        boolean all = !rules.isEmpty() && selectedIds.size() == rules.size();
        if (all) {
            selectAllIcon.setImageResource(R.drawable.ic_check);
            selectAllIcon.setBackground(OneUiKit.circle(this, OneUiKit.blue(this), 0, 0));
        } else {
            selectAllIcon.setImageDrawable(null);
            selectAllIcon.setBackground(OneUiKit.circle(this, Color.TRANSPARENT, 1, OneUiKit.textSub(this)));
        }
        bottomDeleteBar.setVisibility(selectedIds.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onBackPressed() {
        if (selectionMode) {
            exitSelectionMode();
            renderRules();
        } else {
            super.onBackPressed();
        }
    }

    private void renderRules() {
        rulesCard.removeAllViews();
        List<PatternStore.Rule> rules = PatternStore.loadRules(this);

        if (rules.isEmpty()) {
            rulesCard.setBackgroundColor(Color.TRANSPARENT);
            LinearLayout emptyBox = new LinearLayout(this);
            emptyBox.setOrientation(LinearLayout.VERTICAL);
            emptyBox.setGravity(Gravity.CENTER);
            emptyBox.setPadding(OneUiKit.dp(this, 28), OneUiKit.dp(this, 72), OneUiKit.dp(this, 28), OneUiKit.dp(this, 48));

            TextView t = new TextView(this);
            t.setText("No custom patterns yet");
            t.setTextColor(OneUiKit.textPrimary(this));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            t.setGravity(Gravity.CENTER);
            emptyBox.addView(t);

            TextView s = new TextView(this);
            s.setText("Tap + to trigger a custom LED sequence for specific apps, keywords, or callers.");
            s.setTextColor(OneUiKit.textSub(this));
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, OneUiKit.dp(this, 8), 0, 0);
            emptyBox.addView(s);

            rulesCard.addView(emptyBox);
            return;
        }
        rulesCard.setBackground(OneUiKit.rounded(this, OneUiKit.card(this), 26, 0, 0));

        for (int i = 0; i < rules.size(); i++) {
            final PatternStore.Rule rule = rules.get(i);
            if (i > 0) rulesCard.addView(OneUiKit.makeDivider(this));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(OneUiKit.ripple(this, null, 20));
            row.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 16), OneUiKit.dp(this, 18), OneUiKit.dp(this, 16));

            if (selectionMode) {
                boolean isSel = selectedIds.contains(rule.id);
                ImageView cb = new ImageView(this);
                int cbSz = OneUiKit.dp(this, 22);
                int cbPad = OneUiKit.dp(this, 4);
                LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(cbSz, cbSz);
                cbLp.setMargins(0, 0, OneUiKit.dp(this, 16), 0);
                cb.setLayoutParams(cbLp);
                cb.setPadding(cbPad, cbPad, cbPad, cbPad);
                if (isSel) {
                    cb.setImageResource(R.drawable.ic_check);
                    cb.setBackground(OneUiKit.circle(this, OneUiKit.blue(this), 0, 0));
                } else {
                    cb.setBackground(OneUiKit.circle(this, Color.TRANSPARENT, 1, OneUiKit.textSub(this)));
                }
                row.addView(cb);
            }

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView nameTv = new TextView(this);
            nameTv.setText(rule.name.isEmpty() ? "Custom pattern" : rule.name);
            nameTv.setTextColor(OneUiKit.textPrimary(this));
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            textCol.addView(nameTv);

            StringBuilder sub = new StringBuilder();
            if (rule.keyword != null && !rule.keyword.trim().isEmpty()) {
                sub.append("\"").append(rule.keyword.trim()).append("\"");
            }
            if (rule.appLabel != null && !rule.appLabel.isEmpty()) {
                if (sub.length() > 0) sub.append(" • ");
                sub.append(rule.appLabel);
            }
            sub.append(" • ").append(rule.steps.size()).append(rule.steps.size() == 1 ? " step" : " steps");

            TextView subTv = new TextView(this);
            subTv.setText(sub.toString());
            subTv.setTextColor(OneUiKit.textSub(this));
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            subTv.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
            textCol.addView(subTv);
            row.addView(textCol);

            if (!selectionMode) {
                View vDiv = new View(this);
                vDiv.setBackgroundColor(OneUiKit.divider(this));
                LinearLayout.LayoutParams vdLp = new LinearLayout.LayoutParams(OneUiKit.dp(this, 1), OneUiKit.dp(this, 22));
                vdLp.setMargins(OneUiKit.dp(this, 10), 0, OneUiKit.dp(this, 12), 0);
                vDiv.setLayoutParams(vdLp);
                row.addView(vDiv);

                OneUiKit.OneUiSwitch sw = new OneUiKit.OneUiSwitch(this);
                sw.setChecked(rule.enabled);
                sw.setOnCheckedChangeListener((s, checked) -> {
                    rule.enabled = checked;
                    PatternStore.upsertRule(this, rule);
                });
                row.addView(sw);
            }

            row.setOnClickListener(v -> {
                if (selectionMode) {
                    if (selectedIds.contains(rule.id)) selectedIds.remove(rule.id);
                    else selectedIds.add(rule.id);
                    updateSelectionHeader();
                    renderRules();
                } else {
                    Intent it = new Intent(this, PatternEditorActivity.class);
                    it.putExtra("rule_id", rule.id);
                    startActivity(it);
                }
            });

            row.setOnLongClickListener(v -> {
                if (!selectionMode) {
                    enterSelectionMode(rule.id);
                    return true;
                }
                return false;
            });

            rulesCard.addView(row);
        }
    }
}
