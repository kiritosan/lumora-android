package com.lumora.app;

import android.graphics.Bitmap;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Extruded silhouettes projected through a native 3D camera; shared by the room and widgets. */
final class KeepsakeRenderer {
    static final String[] SHAPES = {"圆形吧唧", "心形吧唧", "星形徽章", "花瓣徽章", "方形吧唧", "椭圆徽章", "票根徽章"};
    static final String[] PALETTES = {"海月蓝金", "樱雾蔷薇", "鸢尾星河", "蜜桃香槟"};
    static final int[] COLOR_A = {0xff2c9eae, 0xffc56892, 0xff7166c2, 0xffdf946e};
    static final int[] COLOR_B = {0xfff3d18d, 0xfff2d4e3, 0xff9ee3d5, 0xffffe4ac};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path shape = new Path(), detail = new Path();
    private final RectF rect = new RectF();
    private final Camera camera = new Camera();
    private final Matrix matrix = new Matrix();

    static void silhouette(Path out, int kind, float radius) {
        out.rewind();
        if (kind == 1) {
            out.moveTo(0, radius * .88f);
            out.cubicTo(-radius * 1.55f, -.12f * radius, -.73f * radius, -1.28f * radius, 0, -.57f * radius);
            out.cubicTo(.73f * radius, -1.28f * radius, radius * 1.55f, -.12f * radius, 0, radius * .88f);
        } else if (kind == 2 || kind == 3) {
            int points = kind == 2 ? 10 : 120;
            for (int i = 0; i < points; i++) {
                double a = i * Math.PI * 2 / points - Math.PI / 2;
                float r = radius * (kind == 2 ? (i % 2 == 0 ? 1 : .53f) : .87f + .12f * (float) Math.cos(a * 6));
                float x = r * (float) Math.cos(a), y = r * (float) Math.sin(a);
                if (i == 0) out.moveTo(x, y); else out.lineTo(x, y);
            }
        } else if (kind == 4) {
            out.addRoundRect(-radius * .91f, -radius * .91f, radius * .91f, radius * .91f,
                radius * .2f, radius * .2f, Path.Direction.CW);
        } else if (kind == 6) {
            out.moveTo(-radius * .76f, -radius);
            out.lineTo(radius * .76f, -radius);
            out.lineTo(radius * .9f, -radius * .8f);
            out.lineTo(radius * .9f, -radius * .22f);
            out.quadTo(radius * .57f, 0, radius * .9f, radius * .22f);
            out.lineTo(radius * .9f, radius * .8f);
            out.lineTo(radius * .76f, radius);
            out.lineTo(-radius * .76f, radius);
            out.lineTo(-radius * .9f, radius * .8f);
            out.lineTo(-radius * .9f, radius * .22f);
            out.quadTo(-radius * .57f, 0, -radius * .9f, -radius * .22f);
            out.lineTo(-radius * .9f, -radius * .8f);
        } else {
            out.addOval(-radius, -radius * (kind == 5 ? .74f : 1), radius,
                radius * (kind == 5 ? .74f : 1), Path.Direction.CW);
        }
        out.close();
    }

    private void project(Canvas c, float pitch, float yaw, float z) {
        camera.save();
        camera.rotateX(pitch);
        camera.rotateY(yaw);
        camera.translate(0, 0, z);
        camera.getMatrix(matrix);
        camera.restore();
        c.concat(matrix);
    }

    void badge(Canvas c, float cx, float cy, float radius, int kind, Bitmap artwork,
               float pitch, float yaw, float phase, boolean resin, int colorA, int colorB, LiquidMotion liquid) {
        c.save();
        c.translate(cx, cy);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(0, radius * .85f, radius * 1.2f,
            0x72000000, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawOval(-radius * 1.3f, radius * .65f, radius * 1.3f, radius * 1.35f, p);
        p.setShader(null);
        silhouette(shape, kind, radius);
        // Successive depth planes form the rolled edge of a stamped badge, rather than a flat oval.
        boolean back = Math.cos(Math.toRadians(yaw)) < 0;
        for (int layer = 12; layer >= 0; layer--) {
            c.save();
            project(c, pitch, yaw, (back ? -1 : 1) * layer * radius * .012f);
            int shade = 58 + (12 - layer) * 9;
            p.setColor(Color.rgb(shade + 22, shade + 12, shade));
            c.drawPath(shape, p);
            c.restore();
        }
        c.save();
        project(c, pitch, yaw, 0);
        p.setShader(new LinearGradient(-radius, -radius, radius, radius,
            new int[]{0xfffff8e1, 0xffc8a463, 0xff655a48, 0xfff6dfab, 0xffa48a58},
            null, Shader.TileMode.CLAMP));
        c.drawPath(shape, p);
        p.setShader(null);
        if (back) {
            c.scale(-1, 1);
            p.setColor(0xffa4a9a6);
            c.save(); c.scale(.87f, .87f); c.drawPath(shape, p); c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(radius * .045f);
            p.setColor(0xffdfe6df);
            c.drawRoundRect(-radius * .61f, -radius * .09f, radius * .61f, radius * .09f,
                radius * .08f, radius * .08f, p);
            c.drawLine(-radius * .5f, 0, radius * .51f, radius * .04f, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(radius * .1f); p.setTextAlign(Paint.Align.CENTER); p.setColor(0xff46534c);
            c.drawText("L U M O R A", 0, radius * .4f, p);
        } else {
            c.save(); c.scale(.935f, .935f); c.clipPath(shape);
            rect.set(-radius, -radius, radius, radius);
            p.setColor(0xfff5f0e5);
            if (artwork != null && !artwork.isRecycled()) c.drawBitmap(artwork, null, rect, p);
            else { p.setColor(0xffb6c6bf); c.drawRect(rect, p); }
            if (resin) drawResin(c, radius, colorA, colorB, liquid, phase);
            // Three narrow spectral ribbons and a broad dome reflection track the viewing angle.
            float sweep = (float) Math.sin(phase * .8f + yaw * .025f) * radius;
            p.setShader(new LinearGradient(sweep - radius * .48f, -radius, sweep + radius * .38f, radius,
                new int[]{0x00ffffff, 0x12b7e7ee, 0x38fff6d7, 0x16e5bce8, 0x00ffffff},
                null, Shader.TileMode.CLAMP));
            c.drawRect(rect, p); p.setShader(null);
            p.setShader(new RadialGradient(-radius * .35f + yaw * radius / 130,
                -radius * .55f + pitch * radius / 140, radius * 1.3f,
                new int[]{0x45ffffff, 0x06ffffff, 0x260d2725}, null, Shader.TileMode.CLAMP));
            c.drawRect(rect, p); p.setShader(null);
            c.restore();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, radius * .018f));
            p.setColor(0xb3fff6db); c.drawPath(shape, p); p.setStyle(Paint.Style.FILL);
            c.save(); c.scale(.88f, .88f); c.clipPath(shape);
            p.setColor(0x85ffffff); p.setStrokeWidth(radius * .022f); p.setStyle(Paint.Style.STROKE);
            c.drawArc(-radius, -radius, radius, radius, 210, 68, false, p);
            p.setStyle(Paint.Style.FILL); c.restore();
        }
        c.restore(); c.restore();
    }

    private void drawResin(Canvas c, float r, int a, int b, LiquidMotion liquid, float phase) {
        p.setColor((a & 0xffffff) | 0x55000000); c.drawRect(-r, -r, r, r, p);
        for (int layer = 0; layer < 3; layer++) {
            detail.rewind(); detail.moveTo(-r, r);
            for (int step = 0; step <= 32; step++) {
                float x = -r + 2 * r * step / 32;
                float y = r * (.10f + layer * .15f) + (float) Math.sin(step * .24f + phase * 1.7f + layer) * r * .055f
                    + x * (liquid == null ? 0 : liquid.surfaceTilt) * .24f;
                detail.lineTo(x, y);
            }
            detail.lineTo(r, r); detail.close();
            p.setShader(new LinearGradient(0, -r * .2f, 0, r, (a & 0xffffff) | 0x65000000,
                (b & 0xffffff) | 0xa0000000, Shader.TileMode.CLAMP));
            c.drawPath(detail, p); p.setShader(null);
        }
        if (liquid != null) for (int i = 0; i < LiquidMotion.COUNT; i++) {
            float x = liquid.x[i] * r, y = liquid.y[i] * r;
            float size = r * (.008f + (i % 6) * .0028f);
            p.setColor(i % 3 == 0 ? 0xfffbe5ac : (b & 0xffffff) | 0xdc000000);
            if (i % 9 == 0) {
                p.setStrokeWidth(r * .006f);
                c.drawLine(x - size * 2, y, x + size * 2, y, p);
                c.drawLine(x, y - size * 2, x, y + size * 2, p);
            } else c.drawCircle(x, y, size, p);
        }
        // Crescent, tiny pressed petals and a constellation sealed between the resin layers.
        p.setColor(0xfff5dca4); c.drawCircle(-r * .30f, -r * .36f, r * .13f, p);
        p.setColor((a & 0xffffff) | 0xff000000); c.drawCircle(-r * .25f, -r * .40f, r * .12f, p);
        for (int flower = 0; flower < 3; flower++) {
            float x = r * (.29f - flower * .25f), y = r * (.48f + flower * .075f);
            for (int petal = 0; petal < 5; petal++) {
                double angle = petal * Math.PI * 2 / 5;
                p.setColor((b & 0xffffff) | 0xb0000000);
                c.drawCircle(x + (float) Math.cos(angle) * r * .045f,
                    y + (float) Math.sin(angle) * r * .045f, r * .036f, p);
            }
            p.setColor(0xffffe5a1); c.drawCircle(x, y, r * .019f, p);
        }
        p.setColor(0x9fffffff); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * .006f);
        for (int i = 0; i < 7; i++) c.drawCircle(r * (.25f + (i % 3) * .12f),
            r * (-.66f + i * .11f), r * (.015f + (i % 3) * .006f), p);
        p.setStyle(Paint.Style.FILL);
    }

    void shelf(Canvas c, int width, int height, java.util.List<Bitmap> art, int selected, float phase) {
        int count = Math.min(6, art.size());
        int cols = count <= 3 ? Math.max(1, count) : 3;
        int rows = (count + cols - 1) / cols;
        float cellW = width / (float) cols, cellH = height / (float) Math.max(1, rows);
        for (int row = 0; row < rows; row++) {
            float base = cellH * (row + .84f);
            p.setShader(new LinearGradient(0, base, 0, base + cellH * .11f, 0xff9e8057, 0xff3b3329, Shader.TileMode.CLAMP));
            c.drawRoundRect(width * .035f, base, width * .965f, base + cellH * .09f, 5, 5, p); p.setShader(null);
            p.setColor(0xffead4a7); c.drawRect(width * .04f, base, width * .96f, base + 2, p);
        }
        for (int i = 0; i < count; i++) {
            float cx = cellW * (i % cols + .5f), base = cellH * (i / cols + .84f);
            float r = Math.min(cellW * .38f, cellH * .34f);
            p.setColor(0xffb8a17a); p.setStrokeWidth(Math.max(2, r * .035f));
            c.drawLine(cx - r * .40f, base, cx, base - r * 1.5f, p);
            c.drawLine(cx + r * .40f, base, cx, base - r * 1.5f, p);
            badge(c, cx, base - r * 1.04f, r, 0, art.get(i), -9,
                i == selected ? (float) Math.sin(phase) * 28 : -8 + i * 4, phase + i, false, 0, 0, null);
        }
    }
}
