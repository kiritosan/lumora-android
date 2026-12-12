package com.lumora.app;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;

import java.util.Random;

/** A print has its own physical proportions, independent of the viewport and tilt. */
final class PrintFace {
    private static final int WIDTH = ShareCardRenderer.WIDTH;
    private static final int MARGIN = 44;
    private static final int FOOT = 144;
    private static final int WINDOW = WIDTH - 2 * MARGIN;
    private static final int[] LIGHT = {0xffffecc6, 0xfff5faff, 0xffbed8ef, 0xffffcd8d};
    private static final int[] PAPER = {0xfff7f2e7, 0xffedf3ef, 0xfff0eff1};
    private static final int[] CLOTH = {0xff102e2d, 0xff113340, 0xff282e38};
    private static final Typeface NUMBER = Typeface.create("serif", Typeface.ITALIC);
    private static final Bitmap GRAIN = grain();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final BitmapShader texture = new BitmapShader(GRAIN, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    private final RectF window = new RectF();
    private final Path arch = new Path();
    private final LinearGradient sheen = new LinearGradient(0, 0, 840, 480,
        new int[]{0x14392108, 0x04fffae8, 0x59fffff8, 0x0affffef, 0x0f573816},
        null, Shader.TileMode.MIRROR);
    private final LinearGradient seal = new LinearGradient(910, 90, 988, 144,
        new int[]{0xffbd8640, 0xffe9b86b, 0xffffedbf, 0xffbe8546, 0xfff4ca87},
        null, Shader.TileMode.MIRROR);
    private String lastId, lastTitle, serial;
    private CharSequence label;
    private float serialLeft;
    private final Matrix light = new Matrix();
    private LinearGradient metal;
    private int lastLamp = -1;

    static boolean supports(int frame) {
        return frame == DisplayFrame.COTTON || frame == DisplayFrame.MOON;
    }

    // Extreme panoramas and tall phone screenshots get extra mat space, never a crop.
    static int height(int frame, Bitmap photo) {
        if (frame == DisplayFrame.MOON) return 1512;
        if (photo == null || photo.isRecycled()) return 1440;
        float imageHeight = WINDOW * (float) photo.getHeight() / photo.getWidth();
        return Math.max(624, Math.min(1780, Math.round(imageHeight / 2) * 2 + MARGIN + FOOT));
    }

    private static Bitmap grain() {
        Random random = new Random(712);
        int[] pixels = new int[256 * 256];
        for (int i = 0; i < pixels.length; i++) {
            int alpha = random.nextInt(27);
            pixels[i] = (alpha << 24) | (random.nextBoolean() ? 0xffffff : 0x422e1c);
        }
        return Bitmap.createBitmap(pixels, 256, 256, Bitmap.Config.ARGB_8888);
    }

    void draw(Canvas c, int w, int h, Item item, Bitmap photo, int state,
              float x, float y, int frame, int lamp) {
        boolean moon = frame == DisplayFrame.MOON;
        int height = height(frame, photo);
        float scale = Math.min((float) w / WIDTH, (float) h / height);
        c.save();
        c.translate((w - WIDTH * scale) / 2, (h - height * scale) / 2);
        c.scale(scale, scale);
        int material = item == null ? Item.MATERIAL_GOLD : item.material;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(moon ? CLOTH[material] : PAPER[material]);
        c.drawRect(0, 0, WIDTH, height, paint);
        paint.setShader(texture);
        c.drawRect(0, 0, WIDTH, height, paint);
        paint.setShader(null);
        paint.setColor(LIGHT[lamp]);
        paint.setAlpha(moon ? 6 : 32);
        c.drawRect(0, 0, WIDTH, height, paint);
        paint.setColor(0xffffffff);
        if (!moon) {
            light.setTranslate(50 + x * 60, y * 54);
            sheen.setLocalMatrix(light);
            paint.setShader(sheen);
            c.drawRect(0, 0, WIDTH, height, paint);
            paint.setShader(null);
        }
        drawWindow(c, height, item, photo, state, moon);
        if (moon) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            drawGold(c, height, x, y, lamp);
            c.drawPath(arch, paint);
        }
        if (item != null) drawCaption(c, height, item, moon);
        c.restore();
    }

    private void drawWindow(Canvas c, int height, Item item, Bitmap photo, int state, boolean moon) {
        window.set(MARGIN, MARGIN, WIDTH - MARGIN, height - FOOT);
        arch.rewind();
        if (moon) {
            arch.moveTo(window.left, window.bottom);
            arch.lineTo(window.left, 540);
            arch.arcTo(MARGIN, MARGIN, WIDTH - MARGIN, WIDTH - MARGIN, 180, 180, false);
            arch.lineTo(window.right, window.bottom);
            arch.close();
        } else {
            if (photo != null && !photo.isRecycled()) {
                float fit = Math.min(window.width() / photo.getWidth(), window.height() / photo.getHeight());
                window.inset((window.width() - photo.getWidth() * fit) / 2,
                    (window.height() - photo.getHeight() * fit) / 2);
            }
            arch.addRect(window, Path.Direction.CW);
            // Lay the keyline under the print so its inner half cannot tint the photo.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(0x48453725);
            c.drawRect(window, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffffffff);
        }
        c.save();
        c.clipPath(arch);
        if (!moon && photo != null && !photo.isRecycled()) {
            c.drawBitmap(photo, null, window, paint);
        } else {
            c.translate(window.left, window.top);
            ArtworkRenderer.drawBase(c, Math.round(window.width()), Math.round(window.height()),
                item, photo, state);
        }
        c.restore();
    }

    private void drawGold(Canvas c, int height, float x, float y, int lamp) {
        if (lastLamp != lamp) {
            lastLamp = lamp;
            metal = new LinearGradient(0, 0, 580, 320,
                new int[]{0xffbd9257, 0xfff2ce8e, LIGHT[lamp], 0xffca9452, 0xffe6c78d},
                new float[]{0f, .32f, .43f, .63f, 1f}, Shader.TileMode.MIRROR);
        }
        light.setTranslate(26 + x * 64, y * 48);
        metal.setLocalMatrix(light);
        paint.setShader(metal);
        c.drawRect(13, 13, WIDTH - 13, height - 13, paint);
        c.drawCircle(954, 118, 65, paint);
        paint.setStyle(Paint.Style.FILL);
        light.setTranslate(x * 7, y * 5);
        seal.setLocalMatrix(light);
        paint.setShader(seal);
        c.drawCircle(954, 118, 46, paint);
        paint.setShader(metal);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5);
    }

    private void drawCaption(Canvas c, int height, Item item, boolean moon) {
        ink.setColor(moon ? 0xffffffff : 0xff1c3531);
        ink.setShader(moon ? metal : null);
        ink.setTypeface(NUMBER);
        ink.setTextSize(38);
        boolean changed = !TextUtils.equals(lastId, item.id) || !TextUtils.equals(lastTitle, item.title);
        if (changed) {
            lastId = item.id;
            lastTitle = item.title;
            serial = item.serial();
            serialLeft = WIDTH - MARGIN - ink.measureText(serial);
        }
        c.drawText(serial, serialLeft, height - 60, ink);
        ink.setTypeface(Typeface.SERIF);
        ink.setTextSize(55);
        if (changed) {
            String title = item.title == null ? "" : item.title.trim().replace('\n', ' ').replace('\r', ' ');
            label = TextUtils.ellipsize(title, ink, serialLeft - MARGIN - 40, TextUtils.TruncateAt.END);
        }
        c.drawText(label, 0, label.length(), MARGIN, height - 55, ink);
    }
}
