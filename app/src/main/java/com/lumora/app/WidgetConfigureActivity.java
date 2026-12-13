package com.lumora.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** An isolated exhibit draft. Only Apply writes display preferences. */
public final class WidgetConfigureActivity extends Activity {
    private int widgetId, width, height, gesture, section;
    private AppState app;
    private WidgetExhibit config;
    private WidgetPreview preview;
    private String selected;
    private List<Item> items = new ArrayList<>();
    private List<Item> matches = new ArrayList<>();
    private final AppState.DataListener listener = this::dataReady;
    private final TextView[] tabs = new TextView[2];
    private LinearLayout options;
    private TextView status;
    private ScrollView scroll;
    private Button save;
    private boolean conflict;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(widgetId);
        if (widgetId < 0 || info == null || !getPackageName().equals(info.provider.getPackageName())) {
            finish();
            return;
        }
        app = AppState.get(this);
        Bundle size = manager.getAppWidgetOptions(widgetId);
        float density = getResources().getDisplayMetrics().density;
        width = Math.max(110, size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            Math.round(info.minWidth / density)));
        height = Math.max(110, size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
            Math.round(info.minHeight / density)));
        config = WidgetExhibit.load(this, widgetId);
        gesture = WidgetExhibit.prefs(this).getInt("gesture_" + widgetId, 0);
        selected = WidgetExhibit.prefs(this).getString("selection_" + widgetId, null);
        if (config.daily && !LocalDate.now().toString().equals(WidgetExhibit.prefs(this).getString("day_" + widgetId, null))) {
            selected = null;
        }
        if (state != null && state.containsKey("draft")) {
            config = new WidgetExhibit(state.getBundle("draft"));
            gesture = state.getInt("gesture");
            selected = state.getString("selected");
            section = state.getInt("section");
        }
        build();
        app.ensureLoaded();
    }

    private void build() {
        LinearLayout root = Ui.vbox(this);
        root.setBackground(Ui.canvasBackground());
        scroll = new ScrollView(this);
        LinearLayout page = Ui.vbox(this);
        preview = new WidgetPreview(this);
        boolean shortScreen = getResources().getConfiguration().screenHeightDp < 640;
        (shortScreen ? page : root).addView(preview, new LinearLayout.LayoutParams(-1,
            Ui.dp(this, Math.min(278, height + 32))));
        LinearLayout panel = Ui.vbox(this);
        panel.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));
        page.addView(panel);
        LinearLayout row = Ui.actions(this);
        for (int i = 0; i < tabs.length; i++) {
            int index = i;
            tabs[i] = Ui.chip(this, i == 0 ? "展陈样式" : "藏品范围", i == section);
            tabs[i].setOnClickListener(v -> selectSection(index));
            row.addView(tabs[i], Ui.equal());
        }
        panel.addView(row);
        options = Ui.vbox(this);
        panel.addView(options);
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout dock = Ui.vbox(this);
        dock.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 12));
        dock.setBackgroundColor(Ui.CARD);
        status = Ui.text(this, "读取藏品中…", 13, Ui.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        dock.addView(status);
        dock.addView(Ui.spacer(this, 8));
        LinearLayout actions = Ui.actions(this);
        Button cancel = Ui.button(this, "取消", false);
        cancel.setOnClickListener(v -> finish());
        actions.addView(cancel, Ui.equal());
        save = Ui.button(this, "应用到桌面", true);
        save.setId(R.id.widget_save);
        save.setEnabled(false);
        save.setOnClickListener(v -> apply());
        actions.addView(save, new LinearLayout.LayoutParams(0, -2, 2));
        dock.addView(actions);
        root.addView(dock);
        setContentView(root);
    }

    private void apply() {
        if (conflict || !app.storeReady()) return;
        if (AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId) == null) {
            Ui.toast(this, "该组件已移除");
            finish();
            return;
        }
        config.save(this, widgetId, selected, gesture);
        LumoraWidget.refresh(this, widgetId);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
        finish();
    }

    private void selectSection(int index) {
        section = index;
        redraw();
        scroll.smoothScrollTo(0, 0);
        Ui.reveal(options);
    }

    private void redraw() {
        options.removeAllViews();
        for (int i = 0; i < tabs.length; i++) Ui.tab(this, tabs[i], i == section);
        if (!app.storeReady()) return;
        matches = config.candidates(items);
        options.addView(Ui.spacer(this, 14));
        if (section == 0) appearance();
        else collection();
        showPreview(0);
    }

    private void appearance() {
        String[] names = {"光景", "三联", "手记", "圆章架", "弹性章", "流麻"};
        for (int start : new int[]{0, 3}) {
            LinearLayout row = Ui.actions(this);
            for (int i = start; i < start + 3; i++) {
                int index = i;
                TextView cell = Ui.chip(this, names[i], i == config.style);
                cell.setOnClickListener(v -> {
                    config.style = index;
                    gesture = 0;
                    redraw();
                });
                row.addView(cell, Ui.equal());
            }
            options.addView(row);
            options.addView(Ui.spacer(this, 10));
        }
        if (config.style == 2) {
            options.addView(Ui.text(this, "此样式会在桌面展示手记正文。", 14, Ui.COPPER));
            options.addView(Ui.spacer(this, 10));
        }
        choose("外观", WidgetExhibit.THEMES, config.theme, n -> config.theme = n);
        if (config.style < 3) toggle("保留照片全貌和原色", config.fullImage, value -> config.fullImage = value);
        if (config.style >= 4) choose("轮廓", KeepsakeRenderer.SHAPES, config.badgeShape, n -> config.badgeShape = n);
        if (config.style == 5) {
            String[] palettes = new String[KeepsakeRenderer.PALETTES.length + 1];
            palettes[0] = "保留原有配色";
            int index = 0;
            for (int i = 1; i < palettes.length; i++) {
                palettes[i] = KeepsakeRenderer.PALETTES[i - 1];
                if (config.liquidA == KeepsakeRenderer.COLOR_A[i - 1]
                    && config.liquidB == KeepsakeRenderer.COLOR_B[i - 1]) index = i;
            }
            choose("流麻配色", palettes, index, n -> {
                if (n == 0) {
                    WidgetExhibit original = WidgetExhibit.load(this, widgetId);
                    config.liquidA = original.liquidA;
                    config.liquidB = original.liquidB;
                    return;
                }
                config.liquidA = KeepsakeRenderer.COLOR_A[n - 1];
                config.liquidB = KeepsakeRenderer.COLOR_B[n - 1];
            });
        }
    }

    private void collection() {
        choose("展览范围", WidgetExhibit.SOURCES, config.source, n -> config.source = n);
        String[] labels = new String[items.size() + 1];
        labels[0] = "随展览切换";
        int pin = 0;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            labels[i + 1] = item.title + "   /   " + item.serial();
            if (item.id.equals(config.pinned)) pin = i + 1;
        }
        final List<Item> choices = items;
        choose("固定展品", labels, pin, n -> config.pinned = n == 0 ? null : choices.get(n - 1).id);
        if (config.pinned == null) toggle("每日轮换", config.daily, value -> {
            config.daily = value;
            if (value) selected = null;
        });
        toggle("隐藏示例", config.personalOnly, value -> config.personalOnly = value);
        toggle("只看照片", config.photosOnly, value -> config.photosOnly = value);
        toggle("只看有手记的藏品", config.notesOnly, value -> config.notesOnly = value);
    }

    private void choose(String title, String[] labels, int index, IntConsumer changed) {
        LinearLayout choice = Ui.choice(this, title, labels[index]);
        choice.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(labels, index, (dialog, which) -> {
                dialog.dismiss();
                changed.accept(which);
                redraw();
            }).setNegativeButton("取消", null).show());
        options.addView(choice);
        options.addView(Ui.spacer(this, 10));
    }

    private void toggle(String title, boolean value, Consumer<Boolean> changed) {
        Switch control = new Switch(this);
        control.setText(title);
        control.setTextColor(Ui.INK);
        control.setMinHeight(Ui.dp(this, 50));
        control.setChecked(value);
        control.setOnCheckedChangeListener((v, checked) -> {
            changed.accept(checked);
            redraw();
        });
        options.addView(control);
        options.addView(Ui.spacer(this, 8));
    }

    private void showPreview(int direction) {
        LocalDate day = LocalDate.now();
        Item item = config.choose(matches, selected, direction, day, selected == null ? null : day.toString());
        selected = item == null ? null : item.id;
        conflict = config.pinned != null && !config.isPinned(item);
        save.setEnabled(!conflict);
        status.setText(conflict ? "固定展品不在范围内，请调整「藏品范围」" :
            item == null ? "暂无匹配，入藏后自动更新" :
            WidgetExhibit.STYLES[config.style] + "   /   " + matches.size() + " 件   ·   点按预览试用");
        preview.render(width, height, new WidgetExhibit(config.snapshot()), matches, item, gesture,
            () -> selectSection(1 - section), () -> showPreview(1), () -> showPreview(-1),
            () -> { gesture = (gesture + 1) % 3; showPreview(0); });
    }

    private void dataReady() {
        if (!app.storeReady()) {
            if (app.storeError() != null) status.setText(app.storeError());
            save.setEnabled(false);
            return;
        }
        items = app.store().all();
        if (config.pinned != null && items.stream().noneMatch(item -> item.id.equals(config.pinned))) {
            config.pinned = null;
        }
        redraw();
    }

    @Override protected void onResume() {
        super.onResume();
        if (app != null) { app.register(listener); dataReady(); }
    }

    @Override protected void onPause() {
        if (app != null) app.unregister(listener);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (config == null) return;
        out.putBundle("draft", config.snapshot());
        out.putString("selected", selected);
        out.putInt("gesture", gesture);
        out.putInt("section", section);
    }
}
