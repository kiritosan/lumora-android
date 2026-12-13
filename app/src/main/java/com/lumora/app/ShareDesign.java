package com.lumora.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;

/** Immutable print settings survive a trip through the document picker. */
final class ShareDesign {
    private static final int FACE = -1;
    private final int poster;
    private final boolean note;
    private final int frame;
    private final int lamp;
    private final boolean original;
    private final int stageHeight;

    private ShareDesign(int poster, boolean note, int frame, int lamp, boolean original, int height) {
        this.poster = poster;
        this.note = note;
        this.frame = frame;
        this.lamp = lamp;
        this.original = original;
        this.stageHeight = height;
    }

    static ShareDesign poster(int style, boolean note) {
        if (style < 0 || style >= ShareCardRenderer.NAMES.length) {
            throw new IllegalArgumentException("未知分享版式");
        }
        return new ShareDesign(style, note, 0, 0, false, ShareCardRenderer.HEIGHT);
    }

    static ShareDesign face(int frame, int lamp, boolean original, int height) {
        return new ShareDesign(FACE, false, frame, lamp, original, height > 0 ? height : ShareCardRenderer.HEIGHT);
    }

    Bitmap render(Item item, Bitmap photo, int width) {
        if (poster != FACE) return ShareCardRenderer.render(item, photo, poster, note, width);
        int fullHeight = !original && PrintFace.supports(frame) ? PrintFace.height(frame, photo) : stageHeight;
        int height = Math.max(1, Math.round(fullHeight * (float) width / ShareCardRenderer.WIDTH));
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        DisplayFrame display = new DisplayFrame();
        display.setLamp(lamp);
        if (frame == DisplayFrame.EDGE && !original) {
            canvas.scale(1.05f, 1.05f, width / 2f, height / 2f);
        }
        display.draw(canvas, width, height, item, photo, ArtworkRenderer.PHOTO_OK, 0, 0, frame, original);
        return output;
    }

    Bundle save() {
        Bundle state = new Bundle();
        state.putInt("poster", poster);
        state.putBoolean("note", note);
        state.putInt("frame", frame);
        state.putInt("lamp", lamp);
        state.putBoolean("original", original);
        state.putInt("height", stageHeight);
        return state;
    }

    static ShareDesign restore(Bundle state) {
        int style = state.getInt("poster");
        if (style != FACE) return poster(style, state.getBoolean("note"));
        return face(state.getInt("frame"), state.getInt("lamp"), state.getBoolean("original"),
            state.getInt("height"));
    }
}
