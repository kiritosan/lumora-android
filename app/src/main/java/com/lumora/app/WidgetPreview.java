package com.lumora.app;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import java.util.List;

/** Renders snapshots on the store executor. Preview taps never change launcher preferences. */
final class WidgetPreview extends FrameLayout {
    private volatile int generation;

    WidgetPreview(Context context) {
        super(context);
        setBackground(new AstralBackdrop());
    }

    void render(int width, int height, WidgetExhibit exhibit, List<Item> candidates,
                Item selected, int gesture, Runnable configure, Runnable next, Runnable previous,
                Runnable play) {
        int token = ++generation;
        Context context = getContext();
        AppState app = AppState.get(context);
        app.io().execute(() -> {
            if (generation != token) return;
            RemoteViews remote = LumoraWidget.compose(app.app(), width, height,
                selected, candidates, exhibit, gesture);
            app.main().post(() -> {
                if (generation != token || !isAttachedToWindow()) return;
                View card = remote.apply(context, this);
                card.setOnClickListener(v -> {
                    if (exhibit.style >= 3 && selected != null) play.run();
                    else if (candidates.size() > 1 && !exhibit.isPinned(selected)) next.run();
                    else configure.run();
                });
                card.findViewById(R.id.widget_art).setContentDescription("展品预览");
                card.findViewById(R.id.widget_configure).setOnClickListener(v -> configure.run());
                card.findViewById(R.id.widget_next).setOnClickListener(v -> next.run());
                card.findViewById(R.id.widget_previous).setOnClickListener(v -> previous.run());
                card.findViewById(R.id.widget_interact).setOnClickListener(v -> play.run());
                removeAllViews();
                addView(card, new LayoutParams(Ui.dp(context, width), Ui.dp(context, height), Gravity.CENTER));
                fit(card);
                Ui.reveal(card);
            });
        });
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (getChildCount() > 0) fit(getChildAt(0));
    }

    private void fit(View card) {
        int pad = Ui.dp(getContext(), 24);
        float scale = Math.min(1f, Math.min((getWidth() - pad) / (float) card.getLayoutParams().width,
            (getHeight() - pad) / (float) card.getLayoutParams().height));
        card.setScaleX(Math.max(0, scale));
        card.setScaleY(Math.max(0, scale));
    }

    @Override protected void onDetachedFromWindow() {
        generation++;
        super.onDetachedFromWindow();
    }
}
