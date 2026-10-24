package com.lumora.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;
import android.test.InstrumentationTestCase;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class KeepsakeTest extends InstrumentationTestCase {
    public void testAllSevenExtrudedShapesRenderFrontBackAndResin() {
        KeepsakeRenderer renderer = new KeepsakeRenderer();
        Bitmap art = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888); art.eraseColor(0xffbd889d);
        Bitmap output = Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888);
        Path path = new Path(); RectF bounds = new RectF();
        try {
            for (int shape = 0; shape < KeepsakeRenderer.SHAPES.length; shape++) {
                KeepsakeRenderer.silhouette(path, shape, 150); path.computeBounds(bounds, true);
                assertFalse(path.isEmpty()); assertTrue(bounds.width() > 150 && bounds.height() > 150);
                output.eraseColor(Color.TRANSPARENT);
                renderer.badge(new Canvas(output), 240, 240, 150, shape, art, -15, 28, 1, false, 0, 0, null);
                int front = output.getPixel(240, 240); assertTrue(Color.alpha(front) > 0);
                output.eraseColor(Color.TRANSPARENT);
                renderer.badge(new Canvas(output), 240, 240, 150, shape, art, -15, 180, 1, false, 0, 0, null);
                assertFalse("backplate must differ from artwork", front == output.getPixel(240, 240));
                output.eraseColor(Color.TRANSPARENT);
                renderer.badge(new Canvas(output), 240, 240, 150, shape, art, -10, 0, 1, true, 0xff168b9a, 0xffffcd86, new LiquidMotion());
                assertTrue(Color.alpha(output.getPixel(240, 240)) > 0);
            }
            assertEquals("rendering never rewrites source art", 0xffbd889d, art.getPixel(20, 20));
        } finally { art.recycle(); output.recycle(); }
    }

    public void testResinColorsActuallyChangePixelsAndSimulationRemainsBounded() {
        KeepsakeRenderer renderer = new KeepsakeRenderer(); LiquidMotion liquid = new LiquidMotion();
        Bitmap output = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
        try {
            renderer.badge(new Canvas(output), 200, 200, 150, 0, null, 0, 0, 0, true, Color.RED, Color.YELLOW, liquid);
            int warm = output.getPixel(200, 265);
            renderer.badge(new Canvas(output), 200, 200, 150, 0, null, 0, 0, 0, true, Color.BLUE, Color.CYAN, liquid);
            assertFalse(warm == output.getPixel(200, 265));
            for (int step = 0; step < 1200; step++) { if (step % 20 == 0) liquid.shake(-1); liquid.step(.033f, 1); }
            for (int i = 0; i < LiquidMotion.COUNT; i++) {
                assertTrue(Float.isFinite(liquid.x[i] + liquid.y[i]));
                assertTrue(Math.abs(liquid.x[i]) <= .86f && Math.abs(liquid.y[i]) <= .84f);
            }
        } finally { output.recycle(); }
    }

    public void testSynthesizedTransientsAreShortValidBoundedPcm() {
        for (int kind = 0; kind < 3; kind++) {
            byte[] wav = KeepsakeSound.wav(kind);
            assertEquals('R', wav[0]); assertEquals('I', wav[1]); assertEquals('W', wav[8]);
            ByteBuffer header = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
            assertEquals(22050, header.getInt(24)); assertEquals(16, header.getShort(34));
            assertEquals(wav.length - 44, header.getInt(40));
            int peak = 0; for (int offset = 44; offset < wav.length; offset += 2) peak = Math.max(peak, Math.abs(header.getShort(offset)));
            assertTrue(peak > 1000 && peak <= 11000);
            assertEquals(0, header.getShort(wav.length - 2));
        }
    }
}
