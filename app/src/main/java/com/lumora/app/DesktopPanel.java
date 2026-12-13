package com.lumora.app;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.List;

/** A live widget gallery and a separate configuration entry for each bound instance. */
final class DesktopPanel extends ScrollView {
    private static final Class<?>[] PROVIDERS = {
        LumoraWidget.Compact.class, LumoraWidget.class, LumoraWidget.Wide.class
    };
    private static final int[][] SIZES = {{156, 156}, {166, 252}, {328, 156}};
    private static final String[] NAMES = {"一瞬", "今日一藏", "光景"};
    private static final String[] CELLS = {"2 × 2", "2 × 3", "4 × 2"};
    private final TextView[] sizes = new TextView[PROVIDERS.length];
    private final WidgetPreview preview;
    private final TextView summary;
    private final LinearLayout installed;
    private final AppWidgetManager manager;
    private int size, gesture;
    private String selection;

    DesktopPanel(Context c) {
        super(c);
        manager = AppWidgetManager.getInstance(c);
        LinearLayout page = Ui.vbox(c);
        page.setPadding(Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 28));
        page.addView(Ui.serifBold(c, "桌面展厅", 26, Ui.INK));
        page.addView(Ui.spacer(c, 14));
        LinearLayout row = Ui.actions(c);
        for (int i = 0; i < sizes.length; i++) {
            int index = i;
            sizes[i] = Ui.chip(c, CELLS[i], i == size);
            sizes[i].setOnClickListener(v -> {
                size = index;
                gesture = 0;
                selection = null;
                Ui.haptic(c, v);
                render(0);
            });
            row.addView(sizes[i], Ui.equal());
        }
        page.addView(row);
        page.addView(Ui.spacer(c, 12));
        preview = new WidgetPreview(c);
        page.addView(preview, new LinearLayout.LayoutParams(-1, Ui.dp(c, 290)));
        page.addView(Ui.spacer(c, 14));
        summary = Ui.text(c, "", 14, Ui.INK);
        page.addView(summary);
        page.addView(Ui.spacer(c, 14));
        Button pin = Ui.button(c, "添加到桌面", true);
        pin.setOnClickListener(v -> requestPin());
        page.addView(pin, new LinearLayout.LayoutParams(-1, -2));
        page.addView(Ui.spacer(c, 24));
        installed = Ui.vbox(c);
        page.addView(installed);
        addView(page);
    }

    void saveState(Bundle out) {
        out.putInt("desktopSize", size);
        out.putInt("desktopPose", gesture);
        out.putString("desktopSelection", selection);
    }

    void restoreState(Bundle in) {
        size = in.getInt("desktopSize");
        gesture = in.getInt("desktopPose");
        selection = in.getString("desktopSelection");
    }

    private ComponentName provider(int index) {
        return new ComponentName(getContext(), PROVIDERS[index]);
    }

    private void requestPin() {
        try {
            if (manager.isRequestPinAppWidgetSupported()
                && manager.requestPinAppWidget(provider(size), null, null)) return;
        } catch (IllegalStateException | SecurityException ignored) {
            // Some launchers advertise pinning but only allow adding from their picker.
        }
        Ui.toast(getContext(), "长按桌面空白处，选择「小部件」→ Lumora → " + NAMES[size]);
    }

    void refresh() {
        Context c = getContext();
        installed.removeAllViews();
        installed.addView(Ui.serifBold(c, "已添加的组件", 19, Ui.INK));
        installed.addView(Ui.spacer(c, 12));
        int count = 0;
        for (int i = 0; i < PROVIDERS.length; i++) {
            for (int id : manager.getAppWidgetIds(provider(i))) {
                WidgetExhibit widget = WidgetExhibit.load(c, id);
                LinearLayout edit = Ui.choice(c, NAMES[i] + "  #" + id, WidgetExhibit.STYLES[widget.style]);
                edit.setOnClickListener(v -> c.startActivity(new Intent(c, WidgetConfigureActivity.class)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)));
                installed.addView(edit, new LinearLayout.LayoutParams(-1, -2));
                installed.addView(Ui.spacer(c, 10));
                count++;
            }
        }
        if (count == 0) installed.addView(Ui.text(c,
            "添加后可在这里单独调整样式、筛选藏品或固定一件。", 14, Ui.MUTED));
        render(0);
    }

    private void render(int direction) {
        Context c = getContext();
        for (int i = 0; i < sizes.length; i++) Ui.tab(c, sizes[i], i == size);
        AppState app = AppState.get(c);
        if (!app.storeReady()) {
            summary.setText(app.storeError() == null ? "正在读取藏品…" : app.storeError());
            return;
        }
        WidgetExhibit widget = WidgetExhibit.defaults(provider(size));
        List<Item> items = widget.candidates(app.store().all());
        LocalDate today = LocalDate.now();
        Item item = widget.choose(items, selection, direction, today, selection == null ? null : today.toString());
        selection = item == null ? null : item.id;
        String hint = item == null ? "暂无藏品" : size == 0 ? "点星芒轻弹" :
            items.size() > 1 ? "点箭头切换" : "点设置调整展品";
        summary.setText(c.getString(R.string.widget_summary, NAMES[size], WidgetExhibit.STYLES[widget.style], hint));
        int previewWidth = Math.min(SIZES[size][0], getResources().getConfiguration().screenWidthDp - 60);
        preview.render(previewWidth, SIZES[size][1], widget, items, item, gesture,
            () -> Ui.toast(c, "添加后点此按钮，设置组件样式和展品"),
            () -> render(1), () -> render(-1), () -> { gesture = (gesture + 1) % 3; render(0); });
    }
}
