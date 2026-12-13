package com.lumora.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Offline, non-exported exhibition room. Only display preferences are persisted. */
public final class KeepsakeActivity extends Activity {
    static final String EXTRA_MODE = "keepsakeMode", EXTRA_IDS = "keepsakeIds";
    private static final String PREFS = "lumora_keepsake";
    private final List<Bitmap> images = new ArrayList<>();
    private AppState app;
    private KeepsakeView room;
    private KeepsakeSound sound;
    private TextView status;
    private LinearLayout shapePicker;
    private LinearLayout colors;
    private Button primary, audioButton;
    private final TextView[] tabs = new TextView[3];
    private int mode, shape, a, b, widgetId = -1, generation;
    private boolean loading, loaded, soundEnabled;
    private final AppState.DataListener listener = this::dataReady;

    static Intent intent(Context c, List<Item> items, int mode) {
        ArrayList<String> ids = new ArrayList<>();
        for (int i = 0; i < Math.min(6, items.size()); i++) ids.add(items.get(i).id);
        return new Intent(c, KeepsakeActivity.class).putExtra(EXTRA_MODE, mode).putStringArrayListExtra(EXTRA_IDS, ids);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        app = AppState.get(this);
        android.content.SharedPreferences preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        mode = Math.max(0, Math.min(2, getIntent().getIntExtra(EXTRA_MODE, preferences.getInt("mode", 0))));
        shape = Math.max(0, Math.min(KeepsakeRenderer.SHAPES.length - 1, preferences.getInt("shape", 0)));
        a = preferences.getInt("a", KeepsakeRenderer.COLOR_A[0]) | 0xff000000;
        b = preferences.getInt("b", KeepsakeRenderer.COLOR_B[0]) | 0xff000000;
        soundEnabled = preferences.getBoolean("sound", true);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
        if (widgetId >= 0) {
            android.appwidget.AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId);
            if (info == null || !getPackageName().equals(info.provider.getPackageName())) widgetId = -1;
            else { WidgetExhibit exhibit = WidgetExhibit.load(this, widgetId); shape = exhibit.badgeShape; a = exhibit.liquidA; b = exhibit.liquidB; }
        }
        if (state != null) { mode = state.getInt("mode", mode); shape = state.getInt("shape", shape); a = state.getInt("a", a); b = state.getInt("b", b); }
        build(); app.ensureLoaded();
    }

    private void build() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackground(Ui.canvasBackground());
        LinearLayout page = Ui.vbox(this); page.setPadding(Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 28));
        LinearLayout heading = Ui.actions(this);
        heading.addView(Ui.serifBold(this, "掌心工作室", 24, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        Button close = Ui.button(this, "收起", false); close.setOnClickListener(v -> finish()); heading.addView(close); page.addView(heading);
        LinearLayout modes = Ui.actions(this);
        String[] names = {"圆章架", "弹性章", "流麻"};
        for (int i = 0; i < 3; i++) {
            final int next = i;
            tabs[i] = Ui.chip(this, names[i], mode == i);
            tabs[i].setOnClickListener(v -> { mode = next; applyMode(); persist(); });
            modes.addView(tabs[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        page.addView(Ui.spacer(this, 16));
        page.addView(modes); page.addView(Ui.spacer(this, 10));
        room = new KeepsakeView(this); room.setId(R.id.keepsake_canvas);
        int height = Math.max(Ui.dp(this, 240), Math.min(Ui.dp(this, 460), getResources().getDisplayMetrics().heightPixels / 2));
        page.addView(room, new LinearLayout.LayoutParams(-1, height)); page.addView(Ui.spacer(this, 10));
        status = Ui.text(this, "正在从藏馆取出展品…", 13, Ui.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); page.addView(status);
        page.addView(Ui.spacer(this, 10));
        shapePicker = Ui.vbox(this);
        page.addView(shapePicker, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout actions = Ui.actions(this);
        primary = Ui.button(this, "轻弹", true); primary.setId(R.id.keepsake_nudge); primary.setOnClickListener(v -> room.nudge());
        actions.addView(primary, new LinearLayout.LayoutParams(0, -2, 1));
        Button flip = Ui.button(this, "翻面", false); flip.setOnClickListener(v -> room.flip()); actions.addView(flip, new LinearLayout.LayoutParams(0, -2, 1));
        Button rest = Ui.button(this, "归位", false); rest.setOnClickListener(v -> room.settle()); actions.addView(rest, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(Ui.spacer(this, 12));
        page.addView(actions);
        page.addView(Ui.spacer(this, 16));
        colors = Ui.vbox(this);
        colors.addView(Ui.text(this, "琉璃与浮光 · 你的专属配色", 14, Ui.INK));
        android.widget.HorizontalScrollView paletteScroll = new android.widget.HorizontalScrollView(this);
        paletteScroll.setHorizontalScrollBarEnabled(false); LinearLayout paletteRow = Ui.actions(this);
        for (int i = 0; i < KeepsakeRenderer.PALETTES.length; i++) {
            final int preset = i;
            Button color = Ui.button(this, KeepsakeRenderer.PALETTES[i], false);
            color.setOnClickListener(v -> { a = KeepsakeRenderer.COLOR_A[preset]; b = KeepsakeRenderer.COLOR_B[preset]; room.setColors(a, b); persist(); });
            android.graphics.drawable.GradientDrawable swatch = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{KeepsakeRenderer.COLOR_A[i], KeepsakeRenderer.COLOR_B[i]});
            swatch.setCornerRadius(Ui.dp(this, 10));
            swatch.setSize(Ui.dp(this, 20), Ui.dp(this, 20));
            color.setCompoundDrawablesRelativeWithIntrinsicBounds(swatch, null, null, null);
            color.setCompoundDrawablePadding(Ui.dp(this, 8));
            paletteRow.addView(color);
        }
        paletteScroll.addView(paletteRow);
        colors.addView(Ui.spacer(this, 10));
        colors.addView(paletteScroll);
        colors.addView(Ui.spacer(this, 10));
        LinearLayout customize = Ui.actions(this);
        Button liquidColor = Ui.button(this, "液体颜色", false); liquidColor.setId(R.id.keepsake_color);
        liquidColor.setOnClickListener(v -> chooseColor(false)); customize.addView(liquidColor, new LinearLayout.LayoutParams(0, -2, 1));
        Button glitterColor = Ui.button(this, "亮片颜色", false); glitterColor.setOnClickListener(v -> chooseColor(true));
        customize.addView(glitterColor, new LinearLayout.LayoutParams(0, -2, 1)); colors.addView(customize); page.addView(colors);
        audioButton = Ui.button(this, "", false); audioButton.setId(R.id.keepsake_sound);
        audioButton.setOnClickListener(v -> { soundEnabled = !soundEnabled; if (sound != null) sound.enabled = soundEnabled; updateAudio(); persist(); });
        colors.addView(Ui.spacer(this, 12));
        page.addView(audioButton);
        page.addView(Ui.spacer(this, 12));
        page.addView(Ui.text(this, "只读展览，不修改收藏。声音轻柔且跟随静音与媒体音量；后台暂停动画、传感器与音效。", 12, Ui.MUTED));
        scroll.addView(page); setContentView(scroll); applyMode(); updateAudio();
    }

    private void applyMode() {
        room.configure(mode, shape, a, b);
        for (int i = 0; i < tabs.length; i++) Ui.tab(this, tabs[i], mode == i);
        shapePicker.removeAllViews();
        if (mode != KeepsakeView.SHELF) {
            shapePicker.addView(Ui.spacer(this, 10));
            LinearLayout choice = Ui.choice(this, "徽章轮廓", KeepsakeRenderer.SHAPES[shape]);
            choice.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("徽章轮廓")
                .setSingleChoiceItems(KeepsakeRenderer.SHAPES, shape, (dialog, index) -> {
                    dialog.dismiss();
                    shape = index;
                    applyMode();
                    persist();
                }).setNegativeButton("取消", null).show());
            shapePicker.addView(choice);
        }
        colors.setVisibility(mode == KeepsakeView.RESIN ? View.VISIBLE : View.GONE);
        primary.setText(mode == 0 ? "拨转" : mode == 1 ? "轻弹" : "轻摇");
        if (loaded) status.setText(mode == 0 ? "轻触选择圆章 · 流光巡展 · 黄铜双层展架" : mode == 1
            ? "轻触弹起 · 拖动抛掷 · 双击翻面 · 边缘可见厚度" : "拖动搅动 · 倾斜流动 · 轻摇落星 · 长按静置");
    }
    private void updateAudio() { audioButton.setText(soundEnabled ? "轻音：开 · 点击静音" : "轻音：关 · 点击开启"); }

    private void chooseColor(boolean glitter) {
        final int previousA = a, previousB = b, color = glitter ? b : a;
        LinearLayout panel = Ui.vbox(this); panel.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), 0);
        TextView preview = Ui.text(this, "", 16, Ui.INK); panel.addView(preview);
        int[] rgb = {Color.red(color), Color.green(color), Color.blue(color)};
        Runnable update = () -> { int value = Color.rgb(rgb[0], rgb[1], rgb[2]); if (glitter) b = value; else a = value;
            preview.setText(String.format(Locale.ROOT, "#%06X", value & 0xffffff)); preview.setBackgroundColor(value);
            preview.setTextColor((rgb[0] * 299 + rgb[1] * 587 + rgb[2] * 114) / 1000 > 145 ? Color.BLACK : Color.WHITE);
            room.setColors(a, b); };
        for (int channel = 0; channel < 3; channel++) {
            final int index = channel; panel.addView(Ui.text(this, new String[]{"红", "绿", "蓝"}[channel], 13, Ui.MUTED));
            SeekBar slider = new SeekBar(this); slider.setMax(255); slider.setProgress(rgb[channel]); slider.setContentDescription(new String[]{"红色分量", "绿色分量", "蓝色分量"}[channel]);
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int value, boolean user) { rgb[index] = value; update.run(); }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            }); panel.addView(slider);
        }
        update.run();
        Runnable revert = () -> { a = previousA; b = previousB; room.setColors(a, b); };
        new AlertDialog.Builder(this).setTitle(glitter ? "调一抹浮光" : "调一池琉璃").setView(panel)
            .setPositiveButton("保存配色", (d, which) -> persist()).setNegativeButton("取消", (d, which) -> revert.run())
            .setOnCancelListener(d -> revert.run()).show();
    }

    private void persist() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("mode", mode).putInt("shape", shape)
            .putInt("a", a).putInt("b", b).putBoolean("sound", soundEnabled).apply();
        if (widgetId >= 0 && AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId) != null) {
            WidgetExhibit.prefs(this).edit().putInt("badge_" + widgetId, shape).putInt("liquidA_" + widgetId, a)
                .putInt("liquidB_" + widgetId, b).apply();
            LumoraWidget.refresh(this, widgetId);
        }
    }

    private void dataReady() {
        if (loaded || loading || !app.storeReady()) { if (!app.storeReady() && app.storeError() != null) status.setText(app.storeError()); return; }
        List<Item> candidates = widgetId >= 0 ? WidgetExhibit.load(this, widgetId).candidates(app.store().all()) : app.store().all();
        List<String> ids = getIntent().getStringArrayListExtra(EXTRA_IDS);
        String first = getIntent().getStringExtra(LumoraWidget.EXTRA_ITEM_ID);
        if (ids != null && !ids.isEmpty()) { first = ids.get(0); final List<String> requested = ids; candidates.removeIf(item -> !requested.contains(item.id)); }
        int start = 0;
        for (int i = 0; i < candidates.size(); i++) if (candidates.get(i).id.equals(first)) start = i;
        final List<Item> snapshots = new ArrayList<>();
        for (int i = 0; i < Math.min(6, candidates.size()); i++) snapshots.add(candidates.get((start + i) % candidates.size()).copy());
        if (snapshots.isEmpty()) { status.setText("当前范围没有展品。返回藏馆后添加或调整布展范围。"); return; }
        loading = true; final int request = ++generation;
        app.io().execute(() -> {
            List<Bitmap> rendered = new ArrayList<>();
            try {
                for (Item item : snapshots) {
                    Bitmap photo = item.isPhoto() ? app.repo().loadPhoto(item.photoName, 480) : null;
                    rendered.add(ArtworkRenderer.badgeBase(320, item, photo));
                }
                runOnUiThread(() -> {
                    if (isDestroyed() || request != generation) { for (Bitmap bitmap : rendered) bitmap.recycle(); return; }
                    images.addAll(rendered); loading = false; loaded = true;
                    room.setArtwork(images, snapshots.get(0).title); applyMode();
                });
            } catch (RuntimeException error) {
                for (Bitmap bitmap : rendered) bitmap.recycle();
                runOnUiThread(() -> { if (!isDestroyed() && request == generation) { loading = false; status.setText("展品暂时无法呈现，请返回后重试。"); } });
            }
        });
    }
    @Override protected void onResume() { super.onResume(); sound = new KeepsakeSound(this, soundEnabled); room.setSound(sound); room.setActive(true); app.register(listener); dataReady(); }
    @Override protected void onPause() { room.setActive(false); room.setSound(null); if (sound != null) { sound.close(); sound = null; } app.unregister(listener); super.onPause(); }
    @Override protected void onDestroy() { generation++; room.release(); for (Bitmap bitmap : images) bitmap.recycle(); images.clear(); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("mode", mode); out.putInt("shape", shape); out.putInt("a", a); out.putInt("b", b); }
}
