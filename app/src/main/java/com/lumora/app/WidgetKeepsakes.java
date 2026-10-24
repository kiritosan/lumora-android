package com.lumora.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.util.ArrayList;
import java.util.List;

/** One static pose per tap. No launcher animation loop, sound playback or alarms. */
final class WidgetKeepsakes {
    private WidgetKeepsakes() { }
    static Bitmap render(Context context, List<Item> candidates, Item selected, WidgetExhibit exhibit, int gesture) {
        List<Bitmap> art = new ArrayList<>();
        Bitmap output = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888);
        try {
            int start = 0;
            for (int i = 0; i < candidates.size(); i++) if (candidates.get(i).id.equals(selected.id)) start = i;
            int count = exhibit.style == 3 ? Math.min(6, candidates.size()) : 1;
            for (int i = 0; i < count; i++) {
                Item item = candidates.get((start + i) % candidates.size());
                Bitmap photo = item.isPhoto() ? AppState.get(context).repo().loadPhoto(item.photoName, 320) : null;
                art.add(ArtworkRenderer.renderArtBitmap(240, 240, item, photo,
                    item.isPhoto() && photo == null ? ArtworkRenderer.PHOTO_FAILED : ArtworkRenderer.PHOTO_OK));
            }
            Canvas canvas = new Canvas(output); canvas.drawColor(WidgetAppearance.paper(exhibit.theme));
            KeepsakeRenderer renderer = new KeepsakeRenderer();
            if (exhibit.style == 3) renderer.shelf(canvas, 480, 360, art, 0, gesture * 1.4f);
            else {
                LiquidMotion liquid = new LiquidMotion();
                if (gesture > 0) { liquid.shake(gesture == 1 ? -1 : 1); for (int i = 0; i < 28; i++) liquid.step(.033f, gesture == 1 ? -.8f : .8f); }
                renderer.badge(canvas, 240, gesture == 1 && exhibit.style == 4 ? 150 : 180, 136,
                    exhibit.badgeShape, art.get(0), -12 + gesture * 8,
                    (exhibit.style == 5 ? new float[]{-18, 22, -32} : new float[]{-18, 28, 180})[gesture], gesture,
                    exhibit.style == 5, exhibit.liquidA, exhibit.liquidB, liquid);
            }
            return output;
        } catch (RuntimeException error) { output.recycle(); throw error; }
        finally { for (Bitmap bitmap : art) bitmap.recycle(); }
    }
}
