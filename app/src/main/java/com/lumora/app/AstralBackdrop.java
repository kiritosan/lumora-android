package com.lumora.app;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** A fixed sky map behind the active exhibit. All geometry is relative to the viewport. */
final class AstralBackdrop extends Drawable {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearGradient sky;

    @Override protected void onBoundsChange(Rect bounds) {
        if (bounds.isEmpty()) return;
        sky = new LinearGradient(0, 0, bounds.width(), bounds.height(),
            new int[]{0xff121b2d, 0xff293f54, 0xff152235}, null, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float w = bounds.width(), h = bounds.height();
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(sky);
        canvas.drawRect(bounds, pen);
        pen.setShader(null);
        float unit = Math.min(w / 320, h / 120);
        pen.setColor(0x30e9ce95);
        pen.setStrokeWidth(Math.max(1, unit * .65f));
        pen.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            canvas.drawCircle(w * .83f, h * .35f, unit * (61 + i * 28), pen);
        }
        canvas.drawLine(w * .33f, h, w, 0, pen);
        pen.setStyle(Paint.Style.FILL);
        for (int i = 1; i < 44; i++) {
            float x = w * ((i * 73) % 101) / 101f;
            float y = h * ((i * i * 31) % 97) / 97f;
            pen.setColor(i % 3 == 0 ? 0xaaf5d89c : 0x66d2dfee);
            canvas.drawCircle(x, y, unit * (i % 4 + 1) * .27f, pen);
        }
        pen.setColor(0xfff8db9b);
        float x = w * .83f, y = h * .35f;
        canvas.drawOval(x - unit, y - 12 * unit, x + unit, y + 12 * unit, pen);
        canvas.drawOval(x - 8 * unit, y - unit, x + 8 * unit, y + unit, pen);
        canvas.drawCircle(x, y, 2.6f * unit, pen);
    }

    @Override public void setAlpha(int alpha) { pen.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { pen.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
