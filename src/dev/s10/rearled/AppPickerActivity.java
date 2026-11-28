package dev.s10.rearled;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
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
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AppPickerActivity extends Activity {

    private static class AppEntry {
        final String label;
        final String pkg;
        final Drawable icon;
        AppEntry(String label, String pkg, Drawable icon) {
            this.label = label; this.pkg = pkg; this.icon = icon;
        }
    }

    private SharedPreferences prefs;
    private final List<AppEntry> allApps = new ArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private OneUiKit.CollapsingScaffold scaffold;
    private LinearLayout listCard;
    private LinearLayout loaderWrap;
    private LinearLayout searchBarOverlay;
    private EditText searchBox;
    private LinearLayout filterTile;
    private TextView filterTitle, filterStatus;
    private boolean onlyEnabled = false;
    private boolean appsLoaded = false;
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LedController.ensureDefaults(this);
        prefs = getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);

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
                String label = pm.getApplicationLabel(ai).toString();
                Drawable icon = pm.getApplicationIcon(ai);
                loaded.add(new AppEntry(label, ai.packageName, icon));
            }
            Collections.sort(loaded, (a, b) -> {
                boolean aOn = !"OFF".equals(prefs.getString(LedController.PREFIX_APP + a.pkg, "OFF"));
                boolean bOn = !"OFF".equals(prefs.getString(LedController.PREFIX_APP + b.pkg, "OFF"));
                if (aOn != bOn) return aOn ? -1 : 1;
                return a.label.compareToIgnoreCase(b.label);
            });
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                allApps.clear();
                allApps.addAll(loaded);
                appsLoaded = true;
                loaderWrap.setVisibility(View.GONE);
                listCard.setVisibility(View.VISIBLE);
                renderList();
            });
        }).start();
    }

    private void buildUi() {
        scaffold = new OneUiKit.CollapsingScaffold(this, "App colors", true);

        ImageView searchBtn = OneUiKit.makeIconBtn(this, R.drawable.ic_search);
        searchBtn.setOnClickListener(v -> openSearch());
        scaffold.rightSlot.addView(searchBtn);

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
                currentQuery = s.toString().trim().toLowerCase();
                if (appsLoaded) renderList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchBarOverlay.addView(searchBox);

        TextView clearBtn = new TextView(this);
        clearBtn.setText("✕");
        clearBtn.setTextColor(OneUiKit.textPrimary(this)); // Crisp white in Dark mode, dark in Light mode!
        clearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setBackground(OneUiKit.rippleCircle(this));
        int xSz = OneUiKit.dp(this, 44);
        clearBtn.setLayoutParams(new LinearLayout.LayoutParams(xSz, xSz));
        clearBtn.setOnClickListener(v -> closeSearch());
        searchBarOverlay.addView(clearBtn);

        scaffold.root.addView(searchBarOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, OneUiKit.dp(this, 56), Gravity.TOP));

        LinearLayout content = scaffold.content;

        // "Enabled apps only" One UI Tile Card (with ripple)
        filterTile = OneUiKit.makeCard(this);
        LinearLayout fRow = new LinearLayout(this);
        fRow.setOrientation(LinearLayout.HORIZONTAL);
        fRow.setGravity(Gravity.CENTER_VERTICAL);
        fRow.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 16), OneUiKit.dp(this, 22), OneUiKit.dp(this, 16));

        filterTitle = new TextView(this);
        filterTitle.setText("Enabled apps only");
        filterTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        filterTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        fRow.addView(filterTitle);

        filterStatus = new TextView(this);
        filterStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        filterStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        fRow.addView(filterStatus);

        filterTile.addView(fRow);
        filterTile.setOnClickListener(v -> {
            onlyEnabled = !onlyEnabled;
            updateFilterTile();
            if (appsLoaded) renderList();
        });
        updateFilterTile();
        content.addView(filterTile);

        // Samsung One UI 4-Dot Loader (shown while loading installed apps)
        loaderWrap = new LinearLayout(this);
        loaderWrap.setOrientation(LinearLayout.VERTICAL);
        loaderWrap.setGravity(Gravity.CENTER);
        loaderWrap.setPadding(0, OneUiKit.dp(this, 64), 0, OneUiKit.dp(this, 64));
        loaderWrap.addView(new OneUiKit.SamsungFourDotLoader(this));
        content.addView(loaderWrap);

        listCard = OneUiKit.makeCard(this);
        listCard.setVisibility(View.GONE);
        content.addView(listCard);

        setContentView(scaffold.root);
    }

    private void openSearch() {
        searchBarOverlay.setVisibility(View.VISIBLE);
        scaffold.toolbar.setVisibility(View.GONE);
        // Hide expanded header & "Enabled apps only" tile and jump straight to the app list under the 56dp search bar!
        scaffold.expandedHeader.setVisibility(View.GONE);
        filterTile.setVisibility(View.GONE);
        scaffold.content.setPadding(OneUiKit.dp(this, 12), OneUiKit.dp(this, 64), OneUiKit.dp(this, 12), OneUiKit.dp(this, 48));
        scaffold.scroll.scrollTo(0, 0);

        searchBox.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeSearch() {
        searchBox.setText("");
        currentQuery = "";
        searchBarOverlay.setVisibility(View.GONE);
        scaffold.toolbar.setVisibility(View.VISIBLE);
        scaffold.expandedHeader.setVisibility(View.VISIBLE);
        filterTile.setVisibility(View.VISIBLE);
        scaffold.content.setPadding(OneUiKit.dp(this, 12), 0, OneUiKit.dp(this, 12), OneUiKit.dp(this, 48));
        scaffold.scroll.scrollTo(0, 0);

        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        if (appsLoaded) renderList();
    }

    @Override
    public void onBackPressed() {
        if (searchBarOverlay != null && searchBarOverlay.getVisibility() == View.VISIBLE) {
            closeSearch();
        } else {
            super.onBackPressed();
        }
    }

    private void updateFilterTile() {
        if (onlyEnabled) {
            filterTile.setBackground(OneUiKit.ripple(this, OneUiKit.rounded(this, OneUiKit.blue(this), 26, 0, 0), 26));
            filterTitle.setTextColor(Color.WHITE);
            filterStatus.setText("Showing enabled");
            filterStatus.setTextColor(Color.WHITE);
        } else {
            filterTile.setBackground(OneUiKit.ripple(this, OneUiKit.rounded(this, OneUiKit.card(this), 26, 0, 0), 26));
            filterTitle.setTextColor(OneUiKit.textPrimary(this));
            filterStatus.setText("Showing all");
            filterStatus.setTextColor(OneUiKit.textSub(this));
        }
    }

    private void styleColorBadge(TextView badge, String colorName) {
        badge.setText(LedController.colorDisplayName(colorName));
        if ("OFF".equals(colorName)) {
            badge.setTextColor(OneUiKit.textSub(this));
            badge.setBackground(OneUiKit.rounded(this, OneUiKit.pillOff(this), 16, 0, 0));
        } else {
            boolean lightBg = "WHITE".equals(colorName) || "YELLOW".equals(colorName) || "CYAN".equals(colorName);
            badge.setTextColor(lightBg ? Color.BLACK : Color.WHITE);
            badge.setBackground(OneUiKit.rounded(this, LedController.colorToUiHex(colorName), 16, 0, 0));
        }
    }

    private void renderList() {
        listCard.removeAllViews();
        int shown = 0;

        for (AppEntry app : allApps) {
            String curColor = prefs.getString(LedController.PREFIX_APP + app.pkg, "OFF");
            if (onlyEnabled && "OFF".equals(curColor)) continue;
            if (!currentQuery.isEmpty()
                    && !app.label.toLowerCase().contains(currentQuery)
                    && !app.pkg.toLowerCase().contains(currentQuery)) continue;

            if (shown > 0) listCard.addView(OneUiKit.makeDivider(this));
            shown++;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(OneUiKit.ripple(this, null, 20));
            row.setPadding(OneUiKit.dp(this, 18), OneUiKit.dp(this, 12), OneUiKit.dp(this, 18), OneUiKit.dp(this, 12));

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(app.icon);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(OneUiKit.dp(this, 38), OneUiKit.dp(this, 38));
            ivLp.setMargins(0, 0, OneUiKit.dp(this, 14), 0);
            iv.setLayoutParams(ivLp);
            row.addView(iv);

            TextView nameTv = new TextView(this);
            nameTv.setText(app.label);
            nameTv.setTextColor(OneUiKit.textPrimary(this));
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nameTv);

            TextView badge = new TextView(this);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            badge.setGravity(Gravity.CENTER);
            badge.setLayoutParams(new LinearLayout.LayoutParams(OneUiKit.dp(this, 80), OneUiKit.dp(this, 32)));
            styleColorBadge(badge, curColor);
            row.addView(badge);

            row.setOnClickListener(v -> {
                String now = prefs.getString(LedController.PREFIX_APP + app.pkg, "OFF");
                OneUiKit.showColorSwatchDialog(this, app.label, now, chosen -> {
                    prefs.edit().putString(LedController.PREFIX_APP + app.pkg, chosen).apply();
                    styleColorBadge(badge, chosen);
                    if (onlyEnabled && "OFF".equals(chosen)) renderList();
                });
            });

            listCard.addView(row);
        }

        if (shown == 0) {
            listCard.setBackgroundColor(Color.TRANSPARENT);
            TextView empty = new TextView(this);
            empty.setText("No matching apps");
            empty.setTextColor(OneUiKit.textSub(this));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, OneUiKit.dp(this, 64), 0, OneUiKit.dp(this, 48));
            listCard.addView(empty);
        } else {
            listCard.setBackground(OneUiKit.rounded(this, OneUiKit.card(this), 26, 0, 0));
        }
    }
}
