package dev.s10.rearled;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Samsung One UI 4.1 style Multi-App Checklist Picker ("Select apps" / "2/132" header).
 */
public class SelectAppsActivity extends Activity {

    private static class AppEntry {
        final String label;
        final String pkg;
        final Drawable icon;
        AppEntry(String label, String pkg, Drawable icon) {
            this.label = label; this.pkg = pkg; this.icon = icon;
        }
    }

    private final List<AppEntry> allApps = new ArrayList<>();
    private final Set<String> selectedPkgs = new HashSet<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TextView titleTv;
    private LinearLayout listContainer;
    private LinearLayout loaderWrap;
    private LinearLayout searchBarOverlay;
    private EditText searchBox;
    private boolean appsLoaded = false;
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        OneUiKit.applySystemBars(this);

        ArrayList<String> incoming = getIntent().getStringArrayListExtra("selected_pkgs");
        if (incoming != null) selectedPkgs.addAll(incoming);

        buildUi();
        loadAppsAsync();
    }

    private void loadAppsAsync() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> installed = pm.getInstalledApplications(0);
            List<AppEntry> loaded = new ArrayList<>();
            for (ApplicationInfo ai : installed) {
                if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue;
                if (getPackageName().equals(ai.packageName)) continue;
                loaded.add(new AppEntry(pm.getApplicationLabel(ai).toString(), ai.packageName, pm.getApplicationIcon(ai)));
            }
            Collections.sort(loaded, (a, b) -> a.label.compareToIgnoreCase(b.label));
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                allApps.clear();
                allApps.addAll(loaded);
                appsLoaded = true;
                loaderWrap.setVisibility(View.GONE);
                listContainer.setVisibility(View.VISIBLE);
                updateTitle();
                renderList();
            });
        }).start();
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(OneUiKit.bg(this));

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        root.addView(mainCol, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Top One UI 4.1 Toolbar: "<  Select apps (or 2/132)        [Search]"
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(OneUiKit.dp(this, 8), OneUiKit.dp(this, 6), OneUiKit.dp(this, 8), OneUiKit.dp(this, 6));
        toolbar.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, OneUiKit.dp(this, 56)));

        ImageView backBtn = OneUiKit.makeIconBtn(this, R.drawable.ic_back);
        backBtn.setOnClickListener(v -> finishWithResult());
        toolbar.addView(backBtn);

        titleTv = new TextView(this);
        titleTv.setText("Select apps");
        titleTv.setTextColor(OneUiKit.textPrimary(this));
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(OneUiKit.dp(this, 6), 0, 0, 0);
        titleTv.setLayoutParams(tLp);
        toolbar.addView(titleTv);

        ImageView searchBtn = OneUiKit.makeIconBtn(this, R.drawable.ic_search);
        searchBtn.setOnClickListener(v -> openSearch());
        toolbar.addView(searchBtn);

        mainCol.addView(toolbar);

        // Clean One UI helper line under toolbar (just like Samsung's Flash Notification screen)
        TextView hintTv = new TextView(this);
        hintTv.setText("Choose apps for this pattern. Leave none selected to match all apps.");
        hintTv.setTextColor(OneUiKit.textSub(this));
        hintTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hintTv.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 4), OneUiKit.dp(this, 22), OneUiKit.dp(this, 14));
        mainCol.addView(hintTv);

        // Loader
        loaderWrap = new LinearLayout(this);
        loaderWrap.setGravity(Gravity.CENTER);
        loaderWrap.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        loaderWrap.addView(new OneUiKit.SamsungFourDotLoader(this));
        mainCol.addView(loaderWrap);

        // Scrollable App List
        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(OneUiKit.dp(this, 6), 0, OneUiKit.dp(this, 6), OneUiKit.dp(this, 24));
        listContainer.setVisibility(View.GONE);
        sv.addView(listContainer);
        mainCol.addView(sv);

        // One UI Blue "Done" pill button pinned at bottom
        LinearLayout bottomWrap = new LinearLayout(this);
        bottomWrap.setBackgroundColor(OneUiKit.bg(this));
        bottomWrap.setPadding(OneUiKit.dp(this, 20), OneUiKit.dp(this, 10), OneUiKit.dp(this, 20), OneUiKit.dp(this, 18));
        TextView doneBtn = new TextView(this);
        doneBtn.setText("Done");
        doneBtn.setTextColor(Color.WHITE);
        doneBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        doneBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        doneBtn.setGravity(Gravity.CENTER);
        doneBtn.setPadding(0, OneUiKit.dp(this, 14), 0, OneUiKit.dp(this, 14));
        doneBtn.setBackground(OneUiKit.ripple(this, OneUiKit.rounded(this, OneUiKit.blue(this), 24, 0, 0), 24));
        doneBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        doneBtn.setOnClickListener(v -> finishWithResult());
        bottomWrap.addView(doneBtn);
        mainCol.addView(bottomWrap);

        // Inline One UI Search Toolbar Overlay
        searchBarOverlay = new LinearLayout(this);
        searchBarOverlay.setOrientation(LinearLayout.HORIZONTAL);
        searchBarOverlay.setGravity(Gravity.CENTER_VERTICAL);
        searchBarOverlay.setBackgroundColor(OneUiKit.bg(this));
        searchBarOverlay.setPadding(OneUiKit.dp(this, 8), 0, OneUiKit.dp(this, 8), 0);
        searchBarOverlay.setVisibility(View.GONE);

        ImageView closeSearch = OneUiKit.makeIconBtn(this, R.drawable.ic_back);
        closeSearch.setOnClickListener(v -> closeSearch());
        searchBarOverlay.addView(closeSearch);

        searchBox = new EditText(this);
        searchBox.setHint("Search apps");
        searchBox.setHintTextColor(OneUiKit.textSub(this));
        searchBox.setTextColor(OneUiKit.textPrimary(this));
        searchBox.setBackgroundColor(Color.TRANSPARENT);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        OneUiKit.applyBlueCursor(this, searchBox);
        searchBox.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString().trim().toLowerCase();
                if (appsLoaded) renderList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchBarOverlay.addView(searchBox);

        TextView clearBtn = new TextView(this);
        clearBtn.setText("✕");
        clearBtn.setTextColor(OneUiKit.textPrimary(this));
        clearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setBackground(OneUiKit.rippleCircle(this));
        int xSz = OneUiKit.dp(this, 44);
        clearBtn.setLayoutParams(new LinearLayout.LayoutParams(xSz, xSz));
        clearBtn.setOnClickListener(v -> closeSearch());
        searchBarOverlay.addView(clearBtn);

        root.addView(searchBarOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, OneUiKit.dp(this, 56), Gravity.TOP));

        setContentView(root);
    }

    private void openSearch() {
        searchBarOverlay.setVisibility(View.VISIBLE);
        searchBox.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeSearch() {
        searchBox.setText("");
        query = "";
        searchBarOverlay.setVisibility(View.GONE);
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        if (appsLoaded) renderList();
    }

    private void updateTitle() {
        if (selectedPkgs.isEmpty()) {
            titleTv.setText("Select apps");
        } else {
            titleTv.setText(selectedPkgs.size() + "/" + allApps.size());
        }
    }

    private ImageView makeOneUiCheckbox(boolean checked) {
        ImageView cb = new ImageView(this);
        int sz = OneUiKit.dp(this, 22);
        int pad = OneUiKit.dp(this, 4);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.setMargins(0, 0, OneUiKit.dp(this, 18), 0);
        cb.setLayoutParams(lp);
        cb.setPadding(pad, pad, pad, pad);
        cb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        styleCheckbox(cb, checked);
        return cb;
    }

    private void styleCheckbox(ImageView cb, boolean checked) {
        if (checked) {
            cb.setImageResource(R.drawable.ic_check);
            cb.setBackground(OneUiKit.circle(this, OneUiKit.blue(this), 0, 0));
        } else {
            cb.setImageDrawable(null);
            cb.setBackground(OneUiKit.circle(this, Color.TRANSPARENT, 1, OneUiKit.textSub(this)));
        }
    }

    private void renderList() {
        listContainer.removeAllViews();
        for (AppEntry app : allApps) {
            if (!query.isEmpty() && !app.label.toLowerCase().contains(query) && !app.pkg.toLowerCase().contains(query)) {
                continue;
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(OneUiKit.ripple(this, null, 18));
            row.setPadding(OneUiKit.dp(this, 18), OneUiKit.dp(this, 11), OneUiKit.dp(this, 18), OneUiKit.dp(this, 11));

            boolean isChecked = selectedPkgs.contains(app.pkg);
            ImageView cb = makeOneUiCheckbox(isChecked);
            row.addView(cb);

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(app.icon);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(OneUiKit.dp(this, 38), OneUiKit.dp(this, 38));
            ivLp.setMargins(0, 0, OneUiKit.dp(this, 16), 0);
            iv.setLayoutParams(ivLp);
            row.addView(iv);

            TextView nameTv = new TextView(this);
            nameTv.setText(app.label);
            nameTv.setTextColor(OneUiKit.textPrimary(this));
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nameTv);

            row.setOnClickListener(v -> {
                boolean nowChecked = !selectedPkgs.contains(app.pkg);
                if (nowChecked) selectedPkgs.add(app.pkg);
                else selectedPkgs.remove(app.pkg);
                styleCheckbox(cb, nowChecked);
                updateTitle();
            });

            listContainer.addView(row);
        }
    }

    private void finishWithResult() {
        Intent data = new Intent();
        ArrayList<String> outPkgs = new ArrayList<>(selectedPkgs);
        data.putStringArrayListExtra("selected_pkgs", outPkgs);

        String summary;
        if (outPkgs.isEmpty()) {
            summary = "All apps";
        } else if (outPkgs.size() == 1) {
            String singlePkg = outPkgs.get(0);
            String found = singlePkg;
            for (AppEntry a : allApps) {
                if (a.pkg.equals(singlePkg)) { found = a.label; break; }
            }
            summary = found;
        } else {
            summary = outPkgs.size() + " apps";
        }
        data.putExtra("selected_label", summary);
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (searchBarOverlay != null && searchBarOverlay.getVisibility() == View.VISIBLE) {
            closeSearch();
        } else {
            finishWithResult();
        }
    }
}
