package com.lumora.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 视觉常量与程序化 UI 小工具：暖纸/墨青/苔灰/铜/香槟。 */
public final class Ui {

    public static final int PAPER = 0xFFF5F3EE;
    public static final int INK = 0xFF192839;
    public static final int INK_SOFT = 0xFF334457;
    public static final int MUTED = 0xFF566475;
    public static final int COPPER = 0xFF8C5C25;
    public static final int CHAMPAGNE = 0xFFEDCD8E;
    public static final int CARD = 0xFFFFFDF8;
    public static final int LINE = 0xFFE5E6DF;
    public static final int OBSIDIAN = 0xFF121B2D;
    public static final int OBSIDIAN_SURFACE = 0xFF1F3144;
    public static final int OBSIDIAN_LINE = 0xFF2B3A37;
    public static final int BRASS = 0xFFC8A464;
    public static final int VELVET = 0xFF0E1413;

    private static final String[] MATERIAL_NAMES = {"蜜金", "海盐", "银雾"};

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
            c.getResources().getDisplayMetrics());
    }

    public static String materialName(int m) {
        if (m < 0 || m >= MATERIAL_NAMES.length) return MATERIAL_NAMES[0];
        return MATERIAL_NAMES[m];
    }

    public static String dateStr(long ts) {
        return new SimpleDateFormat("yyyy年M月d日", Locale.ROOT).format(new Date(ts));
    }

    public static String dateCompact(long ts) {
        return new SimpleDateFormat("yyyy.MM.dd", Locale.ROOT).format(new Date(ts));
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c.getApplicationContext(), msg, Toast.LENGTH_LONG).show();
    }

    public static void haptic(Context c, View v) {
        if (Settings.hapticsEnabled(c)) {
            v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
        }
    }

    public static GradientDrawable rounded(Context c, int fill, float rDp,
                                         Integer strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, rDp));
        if (strokeColor != null) g.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        return g;
    }

    /** Warm translucent surface: layered rather than flat, with an optical edge. */
    public static GradientDrawable glass(Context c, float radius) {
        GradientDrawable g = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {0xFFFFFFFF, 0xF5FFFEFA, 0xF5E9EEF4});
        g.setCornerRadius(dp(c, Math.min(radius, 12)));
        g.setStroke(Math.max(1, dp(c, 1)), 0xFFCAD1D9);
        return g;
    }

    public static GradientDrawable canvasBackground() {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[] {0xFFF8F7F2, 0xFFF1F2F4, 0xFFDFE5ED});
    }

    /** Dark velvet curator cabinet surface with subtle brass rim. */
    public static GradientDrawable darkGlass(Context c, float radius) {
        GradientDrawable g = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {0xFF26384C, 0xFF19283C, 0xFF121C2D});
        g.setCornerRadius(dp(c, Math.min(radius, 12)));
        g.setStroke(Math.max(1, dp(c, 1)), 0x44EDCD8E);
        return g;
    }

    public static Button darkButton(Context c, String s, boolean accent) {
        Button b = new Button(c);
        b.setText(s);
        b.setStateListAnimator(null);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setAllCaps(false);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setMinWidth(dp(c, 48));
        b.setMinimumWidth(dp(c, 48));
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        GradientDrawable bg = accent
            ? rounded(c, CHAMPAGNE, 24, null, 0)
            : darkGlass(c, 24);
        b.setTextColor(accent ? OBSIDIAN : PAPER);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33EDCD8E),
            bg, rounded(c, 0xFFFFFFFF, 24, null, 0)));
        return b;
    }

    public static TextView darkChip(Context c, String s, boolean selected) {
        TextView t = text(c, s, 12.5f, selected ? OBSIDIAN : 0xFFD9D4C7);
        t.setMinHeight(dp(c, 48));
        t.setMinWidth(dp(c, 54));
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(dp(c, 7), dp(c, 6), dp(c, 7), dp(c, 6));
        t.setFocusable(true);
        restyleDarkChip(c, t, selected);
        return t;
    }

    public static void restyleDarkChip(Context c, TextView t, boolean selected) {
        t.setTextColor(selected ? OBSIDIAN : 0xFFD9D4C7);
        t.setSelected(selected);
        t.setContentDescription(t.getText() + (selected ? "（已选中）" : ""));
        t.setBackground(selected
            ? rounded(c, CHAMPAGNE, 20, null, 0)
            : rounded(c, 0xFF1A2523, 20, 0x44EDCD8E, 1));
    }

    public static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        t.setIncludeFontPadding(true);
        return t;
    }

    public static TextView serif(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        return t;
    }

    public static TextView serifBold(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.create("serif", Typeface.BOLD));
        return t;
    }

    /** 小号大写感展签：字距拉开的上标风格文字。 */
    public static TextView eyebrow(Context c, String s) {
        TextView t = text(c, s, 11f, MUTED);
        t.setLetterSpacing(0.14f);
        return t;
    }

    public static Button button(Context c, String s, boolean filled) {
        Button button = new Button(c);
        button.setStateListAnimator(null);
        button.setAllCaps(false);
        button.setText(s);
        button.setTextSize(14);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinWidth(dp(c, 48));
        button.setMinimumWidth(dp(c, 48));
        button.setMinHeight(dp(c, 50));
        button.setMinimumHeight(dp(c, 50));
        button.setPadding(dp(c, 10), dp(c, 7), dp(c, 10), dp(c, 7));
        button.setTextColor(new ColorStateList(new int[][]{
            {-android.R.attr.state_enabled}, {}}, new int[]{filled ? 0xff9ca7b4 : MUTED, filled ? PAPER : INK}));
        GradientDrawable face = filled ? darkGlass(c, 9) : rounded(c, 0xfffdfcf9, 9, 0xffb8c1cb, 1);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55d9b878), face, null));
        return button;
    }

    /** The middle divider reserves space without adding dummy children or stealing taps. */
    public static LinearLayout actions(Context c) {
        LinearLayout row = hbox(c);
        GradientDrawable gap = new GradientDrawable();
        gap.setColor(Color.TRANSPARENT);
        gap.setSize(dp(c, 10), 1);
        row.setDividerDrawable(gap);
        row.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return row;
    }

    public static LinearLayout.LayoutParams equal() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    public static LinearLayout choice(Context c, String title, String value) {
        LinearLayout row = actions(c);
        row.setMinimumHeight(dp(c, 54));
        row.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        row.setBackground(rounded(c, CARD, 9, 0xffc6cdd5, 1));
        touchSurface(c, row, 9);
        row.addView(text(c, title, 14, INK));
        TextView detail = text(c, value, 13, MUTED);
        detail.setGravity(android.view.Gravity.END);
        detail.setMaxLines(2);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(detail, equal());
        row.addView(text(c, "›", 21, COPPER));
        row.setContentDescription(title + "，" + value);
        return row;
    }

    public static void reveal(View view) {
        if (!animationsEnabled(view.getContext())) return;
        view.animate().cancel();
        view.setAlpha(.66f);
        view.setTranslationY(dp(view.getContext(), 8));
        view.animate().translationY(0).alpha(1).setDuration(180)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** 可切换 chips；selected 态由调用方刷新。 */
    public static TextView chip(Context c, String s, boolean selected) {
        TextView t = text(c, s, 13f, selected ? PAPER : INK_SOFT);
        t.setMinHeight(dp(c, 48));
        t.setMinWidth(dp(c, 56));
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(dp(c, 9), dp(c, 6), dp(c, 9), dp(c, 6));
        t.setFocusable(true);
        restyleChip(c, t, selected);
        return t;
    }

    public static void restyleChip(Context c, TextView t, boolean selected) {
        t.setTextColor(selected ? PAPER : INK_SOFT);
        t.setSelected(selected);
        t.setContentDescription(t.getText()
            + (selected ? "（已选中）" : ""));
        GradientDrawable face = selected ? rounded(c, INK, 8, CHAMPAGNE, 1.5f)
            : rounded(c, 0xfffdfcf9, 8, 0xffc6cdd5, 1);
        t.setTypeface(Typeface.create(selected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55d9b878), face, null));
    }

    /** A tab has a baseline marker, leaving filled faces for commands. */
    public static void tab(Context c, TextView label, boolean selected) {
        label.setSelected(selected);
        label.setTextColor(selected ? INK : MUTED);
        label.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        label.setContentDescription(label.getText() + (selected ? "，已选中" : ""));
        GradientDrawable rule = rounded(c, selected ? COPPER : 0xffc2cbd5, 1, null, 0);
        rule.setSize(-1, dp(c, selected ? 3 : 1));
        android.graphics.drawable.LayerDrawable line = new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[]{rule});
        line.setLayerGravity(0, android.view.Gravity.BOTTOM | android.view.Gravity.FILL_HORIZONTAL);
        label.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44d9b878), line,
            rounded(c, Color.WHITE, 6, null, 0)));
    }

    public static View hairline(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.75f)));
        v.setLayoutParams(lp);
        return v;
    }

    public static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    public static View spacer(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, hDp)));
        return v;
    }

    /** 内容最大宽 ~720dp，横屏/平板居中。 */
    public static int contentWidth(Context c) {
        int sw = c.getResources().getDisplayMetrics().widthPixels;
        return Math.min(sw, dp(c, 720));
    }

    public static String materialDescription(int material) {
        switch (material) {
            case Item.MATERIAL_SEA: return "海盐 · 把海风留在青蓝的釉面里";
            case Item.MATERIAL_MIST: return "银雾 · 像清晨薄雾，安静而柔和";
            default: return "蜜金 · 为日常镀上一层温暖的琥珀光";
        }
    }

    /** Actionable cards get the same optical touch feedback as buttons. */
    public static void touchSurface(Context c, View v, float radius) {
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x33d9b878), null,
            rounded(c, 0xFFFFFFFF, radius, null, 0)));
        v.setFocusable(true);
    }

    /** 动画总开关（animator_duration_scale=0 → 立即到位）。 */
    public static boolean animationsEnabled(Context c) {
        try {
            float scale = android.provider.Settings.Global.getFloat(
                c.getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale != 0f;
        } catch (Exception e) {
            return true;
        }
    }
}
