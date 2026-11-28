package dev.s10.rearled;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class OneUiKit {

    public static boolean isDark(Context ctx) {
        int mode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int bg(Context ctx)          { return isDark(ctx) ? Color.parseColor("#000000") : Color.parseColor("#F2F2F2"); }
    public static int card(Context ctx)        { return isDark(ctx) ? Color.parseColor("#171717") : Color.parseColor("#FFFFFF"); }
    public static int pillOff(Context ctx)     { return isDark(ctx) ? Color.parseColor("#252528") : Color.parseColor("#E6E6EA"); }
    public static int divider(Context ctx)     { return isDark(ctx) ? Color.parseColor("#2B2B2E") : Color.parseColor("#E2E2E6"); }
    public static int blue(Context ctx)        { return isDark(ctx) ? Color.parseColor("#3E91FF") : Color.parseColor("#0072DE"); }
    public static int textPrimary(Context ctx) { return isDark(ctx) ? Color.parseColor("#FAFAFA") : Color.parseColor("#111111"); }
    public static int textSub(Context ctx)     { return isDark(ctx) ? Color.parseColor("#999999") : Color.parseColor("#6E6E73"); }
    public static int danger(Context ctx)      { return isDark(ctx) ? Color.parseColor("#F05454") : Color.parseColor("#D93025"); }
    public static int rippleColor(Context ctx) { return isDark(ctx) ? Color.parseColor("#2AFFFFFF") : Color.parseColor("#1A000000"); }

    public static int dp(Context ctx, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }

    public static void applySystemBars(Activity act) {
        int bgCol = bg(act);
        act.getWindow().setStatusBarColor(bgCol);
        act.getWindow().setNavigationBarColor(bgCol);
        View decor = act.getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (!isDark(act)) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        decor.setSystemUiVisibility(flags);
    }

    public static GradientDrawable rounded(Context ctx, int fill, int radiusDp, int strokeDp, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0) gd.setStroke(dp(ctx, strokeDp), strokeColor);
        return gd;
    }

    public static GradientDrawable circle(Context ctx, int fill, int strokeDp, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(fill);
        if (strokeDp > 0) gd.setStroke(dp(ctx, strokeDp), strokeColor);
        return gd;
    }

    /** Crisp 2dp One UI Blue blinking text cursor for EditTexts (API 29+) */
    public static void applyBlueCursor(Context ctx, android.widget.EditText et) {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            GradientDrawable cursor = new GradientDrawable();
            cursor.setSize(dp(ctx, 2), dp(ctx, 20));
            cursor.setColor(blue(ctx));
            et.setTextCursorDrawable(cursor);
        }
    }

    /** Native One UI press ripple with rounded mask */
    public static Drawable ripple(Context ctx, Drawable content, int radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(ctx, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor(ctx)), content, mask);
    }

    /** Ripple with rounded bottom corners (for bottom action buttons like "Turn off" / "Test" inside a 26dp card) */
    public static Drawable rippleBottom(Context ctx, int radiusDp) {
        float r = dp(ctx, radiusDp);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        return new RippleDrawable(ColorStateList.valueOf(rippleColor(ctx)), null, mask);
    }

    /** Circular ripple for toolbar icons */
    public static Drawable rippleCircle(Context ctx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor(ctx)), null, mask);
    }

    /**
     * Authentic Samsung One UI 4-Dot Rotating Loading Animation (SeslProgressBar style).
     */
    public static class SamsungFourDotLoader extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] dotColors;
        private float angle = 0f;
        private float breath = 0f;
        private ValueAnimator anim;

        public SamsungFourDotLoader(Context ctx) {
            super(ctx);
            dotColors = new int[]{
                Color.parseColor("#3E91FF"),
                Color.parseColor("#00C795"),
                Color.parseColor("#3E91FF"),
                Color.parseColor("#00C795")
            };
            int sz = dp(ctx, 48);
            setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1100);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                angle = f * 360f;
                breath = (float) Math.sin(f * Math.PI * 2.0);
                invalidate();
            });
            anim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) { anim.cancel(); anim = null; }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float baseOrbit = getWidth() * 0.27f;
            float orbit = baseOrbit + breath * (getWidth() * 0.045f);
            float dotR = getWidth() * 0.105f;

            for (int i = 0; i < 4; i++) {
                double rad = Math.toRadians(angle + i * 90f);
                float x = cx + (float) Math.cos(rad) * orbit;
                float y = cy + (float) Math.sin(rad) * orbit;
                paint.setColor(dotColors[i]);
                canvas.drawCircle(x, y, dotR, paint);
            }
        }
    }

    /**
     * Pixel-perfect Samsung One UI 4.1 Toggle Switch.
     */
    public static class OneUiSwitch extends FrameLayout {
        public interface OnCheckedChangeListener {
            void onCheckedChanged(OneUiSwitch sw, boolean isChecked);
        }

        private boolean checked = false;
        private boolean onBlueBackground = false;
        private final View track;
        private final View thumb;
        private final int travelPx;
        private OnCheckedChangeListener listener;

        public OneUiSwitch(Context ctx) {
            super(ctx);
            int w = dp(ctx, 44);
            int h = dp(ctx, 26);
            int trackW = dp(ctx, 40);
            int trackH = dp(ctx, 19);
            int thumbSz = dp(ctx, 24);
            travelPx = w - thumbSz;

            setClipChildren(false);
            setClipToPadding(false);
            setLayoutParams(new LinearLayout.LayoutParams(w, h));

            track = new View(ctx);
            addView(track, new FrameLayout.LayoutParams(trackW, trackH, Gravity.CENTER));

            thumb = new View(ctx);
            FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(thumbSz, thumbSz, Gravity.CENTER_VERTICAL | Gravity.START);
            thumb.setElevation(dp(ctx, 2));
            addView(thumb, tLp);

            setOnClickListener(v -> setChecked(!checked, true));
            renderVisual(false);
        }

        public void setOnBlueBackground(boolean onBlue) {
            this.onBlueBackground = onBlue;
            renderVisual(false);
        }

        public boolean isChecked() { return checked; }
        public void setChecked(boolean value) { setChecked(value, false); }

        public void setChecked(boolean value, boolean notify) {
            boolean changed = (this.checked != value);
            this.checked = value;
            renderVisual(changed);
            if (notify && changed && listener != null) {
                listener.onCheckedChanged(this, checked);
            }
        }

        public void toggle() { setChecked(!checked, true); }
        public void setOnCheckedChangeListener(OnCheckedChangeListener l) { this.listener = l; }

        private void renderVisual(boolean animate) {
            Context ctx = getContext();
            int trackColor;
            int ringColor;
            if (onBlueBackground && checked) {
                trackColor = Color.parseColor("#1D66CC");
                ringColor = trackColor;
            } else if (checked) {
                trackColor = blue(ctx);
                ringColor = trackColor;
            } else {
                trackColor = isDark(ctx) ? Color.parseColor("#545458") : Color.parseColor("#B8B8BE");
                ringColor = isDark(ctx) ? Color.parseColor("#78787E") : Color.parseColor("#9A9AA0");
            }
            track.setBackground(rounded(ctx, trackColor, 10, 0, 0));

            GradientDrawable thumbBg = new GradientDrawable();
            thumbBg.setShape(GradientDrawable.OVAL);
            thumbBg.setColor(Color.parseColor("#FAFAFA"));
            int strokePx = Math.max(2, Math.round(1.5f * ctx.getResources().getDisplayMetrics().density));
            thumbBg.setStroke(strokePx, ringColor);
            thumb.setBackground(thumbBg);

            float targetX = checked ? travelPx : 0f;
            if (animate) {
                thumb.animate().translationX(targetX).setDuration(140).start();
            } else {
                thumb.setTranslationX(targetX);
            }
        }
    }

    /** True Samsung One UI App Icon Squircle (superellipse curve) Drawable. */
    public static class SquircleDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float strokePx;
        private final Path path = new Path();

        public SquircleDrawable(int fillColor, float strokePx, int strokeColor) {
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(fillColor);
            this.strokePx = strokePx;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(strokePx);
            strokePaint.setColor(strokeColor);
        }

        private void rebuildPath(Rect r) {
            path.reset();
            float inset = strokePx / 2f;
            float left = r.left + inset;
            float top = r.top + inset;
            float right = r.right - inset;
            float bottom = r.bottom - inset;
            float w = right - left;
            float h = bottom - top;
            float cx = left + w / 2f;
            float cy = top + h / 2f;
            float k = 0.085f;
            path.moveTo(cx, top);
            path.cubicTo(right - w * k, top, right, top + h * k, right, cy);
            path.cubicTo(right, bottom - h * k, right - w * k, bottom, cx, bottom);
            path.cubicTo(left + w * k, bottom, left, bottom - h * k, left, cy);
            path.cubicTo(left, top + h * k, left + w * k, top, cx, top);
            path.close();
        }

        @Override protected void onBoundsChange(Rect bounds) { super.onBoundsChange(bounds); rebuildPath(bounds); }

        @Override
        public void draw(Canvas canvas) {
            if (path.isEmpty()) rebuildPath(getBounds());
            canvas.drawPath(path, fillPaint);
            if (strokePx > 0) canvas.drawPath(path, strokePaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); strokePaint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { fillPaint.setColorFilter(cf); strokePaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    public static Drawable squircle(Context ctx, int fillColor, int strokeDp, int strokeColor) {
        return new SquircleDrawable(fillColor, strokeDp > 0 ? dp(ctx, strokeDp) : 0f, strokeColor);
    }

    public static LinearLayout makeCard(Context ctx) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(ctx, card(ctx), 26, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(ctx, 14));
        card.setLayoutParams(lp);
        return card;
    }

    public static View makeDivider(Context ctx) {
        View d = new View(ctx);
        d.setBackgroundColor(divider(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1) / 2));
        lp.setMargins(dp(ctx, 22), 0, dp(ctx, 22), 0);
        d.setLayoutParams(lp);
        return d;
    }

    public static TextView makeSubheader(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(textSub(ctx));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(ctx, 20), dp(ctx, 10), dp(ctx, 20), dp(ctx, 8));
        tv.setLayoutParams(lp);
        return tv;
    }

    /** Authentic Samsung One UI 4.1 centered compact pill button (like "Preview" / "Náhled") */
    public static TextView makeOneUiPillButton(Context ctx, String text, View.OnClickListener click) {
        TextView btn = new TextView(ctx);
        btn.setText(text);
        btn.setTextColor(textPrimary(ctx));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER);
        btn.setMinWidth(dp(ctx, 176));
        btn.setPadding(dp(ctx, 28), dp(ctx, 11), dp(ctx, 28), dp(ctx, 11));
        btn.setBackground(ripple(ctx, rounded(ctx, pillOff(ctx), 22, 0, 0), 22));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, dp(ctx, 6), 0, dp(ctx, 16));
        btn.setLayoutParams(lp);
        if (click != null) btn.setOnClickListener(click);
        return btn;
    }

    public static void styleSeekBar(Context ctx, SeekBar sb) {
        int b = blue(ctx);
        sb.setThumbTintList(ColorStateList.valueOf(b));
        sb.setProgressTintList(ColorStateList.valueOf(b));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(isDark(ctx) ? Color.parseColor("#3A3A3D") : Color.parseColor("#D0D0D5")));
        sb.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 6));
        sb.setSplitTrack(false);
    }

    public static View makeRadioCircle(Context ctx, boolean selected) {
        FrameLayout wrap = new FrameLayout(ctx);
        int sz = dp(ctx, 22);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        View outer = new View(ctx);
        outer.setBackground(circle(ctx, Color.TRANSPARENT, 2, selected ? blue(ctx) : textSub(ctx)));
        wrap.addView(outer, new FrameLayout.LayoutParams(sz, sz));
        if (selected) {
            View inner = new View(ctx);
            inner.setBackground(circle(ctx, blue(ctx), 0, 0));
            int inSz = dp(ctx, 10);
            wrap.addView(inner, new FrameLayout.LayoutParams(inSz, inSz, Gravity.CENTER));
        }
        return wrap;
    }

    public static ImageView makeIconBtn(Context ctx, int resId) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(textPrimary(ctx));
        iv.setBackground(rippleCircle(ctx));
        int sz = dp(ctx, 44);
        int pad = dp(ctx, 10);
        iv.setPadding(pad, pad, pad, pad);
        iv.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        return iv;
    }

    /** Authentic One UI 4.1 Collapsing Toolbar */
    public static class CollapsingScaffold {
        public final FrameLayout root;
        public final ScrollView scroll;
        public final LinearLayout expandedHeader;
        public final LinearLayout content;
        public final LinearLayout toolbar;
        public final TextView smallTitle;
        public final LinearLayout rightSlot;

        public CollapsingScaffold(Activity act, String titleText, boolean showBack) {
            applySystemBars(act);
            int bgCol = bg(act);

            root = new FrameLayout(act);
            root.setBackgroundColor(bgCol);

            final int toolbarH = dp(act, 56);
            final int expandedH = dp(act, 236);
            final int maxShift = expandedH - toolbarH;

            scroll = new ScrollView(act);
            scroll.setBackgroundColor(bgCol);
            scroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);

            LinearLayout scrollInner = new LinearLayout(act);
            scrollInner.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(scrollInner);

            expandedHeader = new LinearLayout(act);
            expandedHeader.setOrientation(LinearLayout.VERTICAL);
            expandedHeader.setGravity(Gravity.CENTER);
            expandedHeader.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, expandedH));
            expandedHeader.setPadding(dp(act, 20), dp(act, 20), dp(act, 20), toolbarH);

            TextView bigTitle = new TextView(act);
            bigTitle.setText(titleText);
            bigTitle.setTextColor(textPrimary(act));
            bigTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 35);
            bigTitle.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            bigTitle.setGravity(Gravity.CENTER);
            expandedHeader.addView(bigTitle);
            scrollInner.addView(expandedHeader);

            content = new LinearLayout(act);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(act, 12), 0, dp(act, 12), dp(act, 20));
            scrollInner.addView(content);

            root.addView(scroll, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            toolbar = new LinearLayout(act);
            toolbar.setOrientation(LinearLayout.HORIZONTAL);
            toolbar.setGravity(Gravity.CENTER_VERTICAL);
            toolbar.setPadding(dp(act, 8), 0, dp(act, 8), 0);
            toolbar.setTranslationY(maxShift);

            if (showBack) {
                ImageView backBtn = makeIconBtn(act, R.drawable.ic_back);
                backBtn.setOnClickListener(v -> act.finish());
                toolbar.addView(backBtn);
            }

            smallTitle = new TextView(act);
            smallTitle.setText(titleText);
            smallTitle.setTextColor(textPrimary(act));
            smallTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
            smallTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            smallTitle.setAlpha(0f);
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            stLp.setMargins(showBack ? dp(act, 4) : dp(act, 14), 0, 0, 0);
            smallTitle.setLayoutParams(stLp);
            toolbar.addView(smallTitle);

            rightSlot = new LinearLayout(act);
            rightSlot.setOrientation(LinearLayout.HORIZONTAL);
            rightSlot.setGravity(Gravity.CENTER_VERTICAL);
            toolbar.addView(rightSlot);

            root.addView(toolbar, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, toolbarH, Gravity.TOP));

            final int r = Color.red(bgCol), g = Color.green(bgCol), b = Color.blue(bgCol);
            scroll.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
                int maxScrollY = Math.max(1, scrollInner.getHeight() - scroll.getHeight());
                float effectiveRange = Math.min((float) maxShift, (float) maxScrollY);
                float p = Math.min(1f, Math.max(0f, sy / effectiveRange));
                toolbar.setTranslationY(maxShift * (1f - p));
                bigTitle.setAlpha(Math.max(0f, 1f - p * 1.5f));
                smallTitle.setAlpha(Math.max(0f, (p - 0.5f) / 0.5f));
                toolbar.setBackgroundColor(Color.argb((int) (255 * Math.max(0f, (p - 0.45f) / 0.55f)), r, g, b));
            });
        }
    }

    public interface ColorSelectedCallback {
        void onColorSelected(String colorName);
    }

    public static void showColorSwatchDialog(Context ctx, String title, String currentColor, ColorSelectedCallback cb) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(card(ctx));
        box.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 18));

        AlertDialog[] holder = new AlertDialog[1];

        for (int rowIdx = 0; rowIdx < 2; rowIdx++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 6), 0, dp(ctx, 6));
            for (int colIdx = 0; colIdx < 4; colIdx++) {
                final String cName = LedController.COLORS[rowIdx * 4 + colIdx];
                boolean isSelected = cName.equals(currentColor);

                LinearLayout item = new LinearLayout(ctx);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setBackground(ripple(ctx, null, 14));
                item.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                item.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6));

                View swatch = new View(ctx);
                int fill = "OFF".equals(cName) ? pillOff(ctx) : LedController.colorToUiHex(cName);
                int ring = isDark(ctx) ? Color.WHITE : blue(ctx);
                swatch.setBackground(squircle(ctx, fill, isSelected ? 3 : 0, ring));
                swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 48), dp(ctx, 48)));
                item.addView(swatch);

                TextView lbl = new TextView(ctx);
                lbl.setText(LedController.colorDisplayName(cName));
                lbl.setTextColor(isSelected ? blue(ctx) : textSub(ctx));
                lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                lbl.setGravity(Gravity.CENTER);
                lbl.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                lbl.setPadding(0, dp(ctx, 7), 0, 0);
                item.addView(lbl);

                item.setOnClickListener(v -> {
                    cb.onColorSelected(cName);
                    if (holder[0] != null) holder[0].dismiss();
                });
                row.addView(item);
            }
            box.addView(row);
        }

        int theme = isDark(ctx)
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        AlertDialog dlg = new AlertDialog.Builder(ctx, theme)
                .setTitle(title)
                .setView(box)
                .setNegativeButton("Cancel", null)
                .create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(rounded(ctx, card(ctx), 26, 0, 0));
        }
        holder[0] = dlg;
        dlg.show();
    }
}
