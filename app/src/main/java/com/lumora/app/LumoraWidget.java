package com.lumora.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.util.List;

/** Three sizes of offline gallery cards, with independent read-only browsing state.
 * All storage and rendering runs on AppState's shared IO thread, never on the broadcast thread.
 */
public class LumoraWidget extends AppWidgetProvider {

    static final String ACTION_OPEN_ITEM = "com.lumora.app.OPEN_ITEM";
    static final String EXTRA_ITEM_ID = "itemId";
    static final String ACTION_NEXT = "com.lumora.app.WIDGET_NEXT";
    static final String ACTION_PREVIOUS = "com.lumora.app.WIDGET_PREVIOUS";
    static final String ACTION_PLAY = "com.lumora.app.WIDGET_PLAY";
    private static final String PREFS = WidgetExhibit.PREFS;

    public static final class Compact extends LumoraWidget { }
    public static final class Wide extends LumoraWidget { }

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        queueRender(context, ids, goAsync(), 0);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr,
                                           int id, Bundle options) {
        super.onAppWidgetOptionsChanged(context, mgr, id, options);
        queueRender(context, new int[] {id}, goAsync(), 0);
    }

    @Override
    public void onDeleted(Context context, int[] ids) {
        for (int id : ids) WidgetExhibit.remove(context, id);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (ACTION_NEXT.equals(intent.getAction()) || ACTION_PREVIOUS.equals(intent.getAction()) || ACTION_PLAY.equals(intent.getAction())) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            android.appwidget.AppWidgetProviderInfo info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id);
            if (info != null && info.provider.equals(new ComponentName(context, getClass()))) {
                queueRender(context, new int[] {id}, goAsync(), ACTION_PLAY.equals(intent.getAction()) ? 2 : ACTION_NEXT.equals(intent.getAction()) ? 1 : -1);
            }
            return;
        }
        super.onReceive(context, intent);
    }

    /** 藏品变更后刷新所有尺寸；只读藏品，不覆盖每个小组件的选择。 */
    public static void notifyChanged(Context context) {
        AppState app = AppState.get(context);
        app.ensureLoaded();
        final Context appCtx = context.getApplicationContext();
        app.io().execute(() -> {
            AppWidgetManager mgr = AppWidgetManager.getInstance(appCtx);
            for (Class<?> provider : new Class<?>[] {
                LumoraWidget.class, Compact.class, Wide.class
            }) {
                renderIds(appCtx, mgr.getAppWidgetIds(new ComponentName(appCtx, provider)), 0);
            }
        });
    }

    static void refresh(Context context, int id) {
        AppState app = AppState.get(context);
        app.ensureLoaded();
        app.io().execute(() -> renderIds(app.app(), new int[]{id}, 0));
    }

    private static void queueRender(Context context, int[] ids, PendingResult pending,
                                     int direction) {
        Context appCtx = context.getApplicationContext();
        AppState app = AppState.get(appCtx);
        app.ensureLoaded();
        app.io().execute(() -> {
            try {
                renderIds(appCtx, ids, direction);
            } finally {
                pending.finish();
            }
        });
    }

    static Item choose(List<Item> items, String selectedId, boolean advance) {
        if (items.isEmpty()) return null;
        int index = -1;
        if (selectedId != null) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).id.equals(selectedId)) { index = i; break; }
            }
        }
        if (index < 0) {
            index = 0;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).favorite) { index = i; break; }
            }
        } else if (advance) {
            index = (index + 1) % items.size();
        }
        return items.get(index);
    }

    private static void renderIds(Context context, int[] ids, int direction) {
        if (ids == null || ids.length == 0) return;
        AppState app = AppState.get(context);
        // A failed load must never replace a real collection with the empty state.
        if (!app.storeReady()) return;
        List<Item> items = app.store().all();
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        android.content.SharedPreferences prefs =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        for (int id : ids) {
            android.appwidget.AppWidgetProviderInfo info = mgr.getAppWidgetInfo(id);
            if (info == null || !context.getPackageName().equals(info.provider.getPackageName())) continue;
            WidgetExhibit exhibit = WidgetExhibit.load(context, id);
            if (!prefs.contains("style_" + id)) {
                prefs.edit().putInt("style_" + id, exhibit.style).putInt("theme_" + id, exhibit.theme).apply();
            }
            List<Item> candidates = exhibit.candidates(items);
            java.time.LocalDate day = java.time.LocalDate.now();
            if (direction == 2) prefs.edit().putInt("gesture_" + id,
                Math.floorMod(prefs.getInt("gesture_" + id, 0) + 1, 3)).apply();
            Item item = exhibit.choose(candidates, prefs.getString("selection_" + id, null), direction == 2 ? 0 : direction,
                day, prefs.getString("day_" + id, null));
            prefs.edit().putString("selection_" + id, item == null ? null : item.id)
                .putString("day_" + id, day.toString()).apply();
            renderOne(context, mgr, id, item, candidates, exhibit);
        }
    }

    @Override public void onRestored(Context context, int[] oldIds, int[] newIds) {
        for (int i = 0; i < Math.min(oldIds.length, newIds.length); i++) {
            WidgetExhibit.load(context, oldIds[i]).save(context, newIds[i]);
            WidgetExhibit.remove(context, oldIds[i]);
        }
    }

    private static void renderOne(Context context, AppWidgetManager mgr, int id,
                                   Item item, List<Item> candidates, WidgetExhibit exhibit) {
        int count = candidates.size();
        android.appwidget.AppWidgetProviderInfo info = mgr.getAppWidgetInfo(id);
        if (info == null) return;
        Bundle options = mgr.getAppWidgetOptions(id);
        int width = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) : 0;
        int height = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) : 0;
        if (width <= 0) width = info.minWidth > 0 ? Math.round(info.minWidth /
            context.getResources().getDisplayMetrics().density) : 130;
        if (height <= 0) height = info.minHeight > 0 ? Math.round(info.minHeight /
            context.getResources().getDisplayMetrics().density) : 110;
        int gesture = WidgetExhibit.prefs(context).getInt("gesture_" + id, 0);
        RemoteViews views = compose(context, width, height, item, candidates, exhibit, gesture);
        bindActions(context, info, id, item, count, exhibit, views);
        mgr.updateAppWidget(id, views);
    }

    private static void bindActions(Context context, android.appwidget.AppWidgetProviderInfo info,
                                    int id, Item item, int count, WidgetExhibit exhibit, RemoteViews views) {
        boolean interactive = exhibit.style >= 3;
        Intent open = new Intent(context, MainActivity.class).setAction(ACTION_OPEN_ITEM)
            .setData(Uri.parse("lumora://widget/" + id + "/"
                + (item == null ? "home" : item.id)));
        if (item == null) {
            open.setClass(context, WidgetConfigureActivity.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        } else {
            open.putExtra(EXTRA_ITEM_ID, item.id);
            if (interactive) {
                open.setClass(context, KeepsakeActivity.class)
                    .putExtra(KeepsakeActivity.EXTRA_MODE, exhibit.style - 3)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            }
        }
        PendingIntent openPi = PendingIntent.getActivity(context, id, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, openPi);
        Intent next = new Intent(ACTION_NEXT).setComponent(info.provider)
            .setData(Uri.parse("lumora://widget/" + id + "/next"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        views.setOnClickPendingIntent(R.id.widget_next, count > 1 && !exhibit.isPinned(item)
            ? PendingIntent.getBroadcast(context, id, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
            : openPi);
        Intent previous = new Intent(ACTION_PREVIOUS).setComponent(info.provider)
            .setData(Uri.parse("lumora://widget/" + id + "/previous"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        boolean canBrowse = count > 1 && !exhibit.isPinned(item);
        Intent play = new Intent(ACTION_PLAY).setComponent(info.provider)
            .setData(Uri.parse("lumora://widget/" + id + "/play"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        views.setOnClickPendingIntent(R.id.widget_interact, PendingIntent.getBroadcast(context, id, play,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        views.setOnClickPendingIntent(R.id.widget_previous, canBrowse
            ? PendingIntent.getBroadcast(context, id, previous,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : openPi);
        Intent configure = new Intent(context, WidgetConfigureActivity.class)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .setData(Uri.parse("lumora://widget/" + id + "/configure"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        views.setOnClickPendingIntent(R.id.widget_configure, PendingIntent.getActivity(context, id, configure,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    /** Same rendered content for launchers and the in-app preview. Only the host gets intents. */
    static RemoteViews compose(Context context, int width, int height, Item item,
                               List<Item> candidates, WidgetExhibit exhibit, int gesture) {
        int count = candidates.size();
        boolean wide = width >= 238 && width >= height * 1.2f;
        boolean compact = !wide && (height < 190 || width < 126);
        int layout = wide ? R.layout.widget_wide :
            compact ? R.layout.widget_compact : R.layout.widget_collectible;
        RemoteViews views = new RemoteViews(context.getPackageName(), layout);
        WidgetAppearance.apply(views, exhibit.theme);
        boolean interactive = exhibit.style >= 3;
        Bitmap photo = exhibit.style != 1 && !interactive && item != null && item.isPhoto()
            ? AppState.get(context).repo().loadPhoto(item.photoName, 640) : null;
        int state = item != null && item.isPhoto() && photo == null
            ? ArtworkRenderer.PHOTO_FAILED : ArtworkRenderer.PHOTO_OK;
        Item display = item != null ? item
            : Item.newProcedural("", "", Item.MATERIAL_MIST, 2);
        Bitmap artwork;
        if (interactive && item != null) {
            artwork = WidgetKeepsakes.render(context, candidates, item, exhibit, Math.floorMod(gesture, 3));
        } else if (exhibit.style == 1 && item != null) {
            artwork = renderTriptych(context, candidates, item, exhibit);
        } else {
            artwork = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888);
            WidgetAppearance.draw(new android.graphics.Canvas(artwork), 480, 360,
                display, photo, state, exhibit.fullImage, exhibit.theme);
        }
        android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        // AppWidgetService limits bitmap memory to 1.5 screenfuls. Keep spare room for host resources.
        if (artwork.getWidth() * artwork.getHeight() > metrics.widthPixels * metrics.heightPixels) {
            artwork = Bitmap.createScaledBitmap(artwork, 240, 180, true);
        }
        views.setImageViewBitmap(R.id.widget_art, artwork);
        String description = item == null ? "还没有符合范围的藏品"
            : exhibit.style == 1 ? "三联展陈，从“" + item.title + "”开始，点按查看首件藏品"
            : "藏品“" + item.title + "”，点按赏光";
        views.setContentDescription(R.id.widget_art, description);
        if (interactive && item != null) views.setContentDescription(R.id.widget_art,
            WidgetExhibit.STYLES[exhibit.style] + "，藏品“" + item.title + "”，点击进入可拖动、旋转和配色的掌心工作室");
        boolean note = exhibit.style == 2 && item != null;
        boolean canBrowse = count > 1 && !exhibit.isPinned(item);
        boolean play = interactive && item != null;
        // Reserve the full 48dp hit areas and 8dp gutters before exposing another action.
        // Leave 2dp for rounding each independently measured child on fractional-density screens.
        int available = wide ? (width - 22) * 3 / 5 - 2 : width - (compact ? 6 : 18);
        int slots = (available + 8) / 56;
        boolean showPlay = play && slots >= 2;
        int browseSlots = slots - 1 - (showPlay ? 1 : 0);
        show(views, R.id.widget_previous, canBrowse && browseSlots >= 2);
        show(views, R.id.widget_next, canBrowse && browseSlots >= 1);
        show(views, R.id.widget_interact, showPlay);
        views.setContentDescription(R.id.widget_interact, exhibit.style == 3 ? "拨转圆章" :
            exhibit.style == 4 ? "轻弹徽章" : "摇动流麻");
        int room = height - (wide ? 64 : 124);
        float scale = Math.max(1f, context.getResources().getConfiguration().fontScale);
        int lines = (int) (room / (24 * scale));
        boolean textOnly = note && !wide && lines < 2;
        if (textOnly) lines = (int) ((height - 64) / (24 * scale));
        show(views, R.id.widget_art, !textOnly && item != null);
        show(views, R.id.widget_title, item == null || lines >= (note ? 2 : 1));
        show(views, R.id.widget_note, note);
        show(views, R.id.widget_sub, !note && lines >= 2);
        show(views, R.id.widget_brand, !note && lines >= 3 && item != null);
        views.setInt(R.id.widget_note, "setMaxLines", lines >= 3 ? 2 : 1);
        views.setTextViewText(R.id.widget_note, !note ? "" : item.note == null || item.note.trim().isEmpty()
            ? "还没有手记" : item.note.trim());
        views.setTextViewText(R.id.widget_title, item != null ? item.title : "暂无展品");
        views.setTextViewText(R.id.widget_brand, item == null ? "" : WidgetExhibit.STYLES[exhibit.style] + "   /   " + count);
        views.setTextViewText(R.id.widget_sub, item != null
            ? Ui.materialName(item.material) + "   ·   " + (exhibit.isPinned(item) ? "常驻" :
                exhibit.daily ? "每日轮换" : Ui.dateCompact(item.created))
            : "点按设置调整范围");
        return views;
    }

    private static void show(RemoteViews views, int id, boolean visible) {
        views.setViewVisibility(id, visible ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private static Bitmap renderTriptych(Context context, List<Item> items, Item selected, WidgetExhibit exhibit) {
        Bitmap bitmap = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        canvas.drawColor(WidgetAppearance.paper(exhibit.theme));
        int first = 0;
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(selected.id)) first = i;
        int count = Math.min(3, items.size());
        int width = (480 - (count - 1) * 8) / count;
        for (int i = 0; i < count; i++) {
            Item item = items.get((first + i) % items.size());
            Bitmap photo = item.isPhoto() ? AppState.get(context).repo().loadPhoto(item.photoName, 320) : null;
            int state = item.isPhoto() && photo == null ? ArtworkRenderer.PHOTO_FAILED : ArtworkRenderer.PHOTO_OK;
            canvas.save();
            canvas.translate(i * (width + 8), 0);
            canvas.clipRect(0, 0, width, 360);
            WidgetAppearance.draw(canvas, width, 360, item, photo, state, exhibit.fullImage, exhibit.theme);
            canvas.restore();
        }
        return bitmap;
    }

}
