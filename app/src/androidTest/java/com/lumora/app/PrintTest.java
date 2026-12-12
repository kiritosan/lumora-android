package com.lumora.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.test.AndroidTestCase;

/** Static prints use the same composition as the light table and never bake in private notes. */
public final class PrintTest extends AndroidTestCase {
    public void testCottonKeepsLandscapeEdgesAndOriginalColor() {
        Bitmap photo = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888);
        photo.eraseColor(Color.GRAY);
        Canvas c = new Canvas(photo);
        Paint p = new Paint();
        p.setColor(Color.RED);
        c.drawRect(0, 0, 40, 400, p);
        p.setColor(Color.BLUE);
        c.drawRect(560, 0, 600, 400, p);
        Item item = Item.newPhoto("日出", "私密手记", Item.MATERIAL_GOLD, "landscape.jpg");
        ShareDesign design = ShareDesign.face(DisplayFrame.COTTON, 0, false, 0);
        Bitmap print = design.render(item, photo, 1080);
        assertTrue(print.getHeight() < print.getWidth());
        assertEquals(Color.RED, print.getPixel(80, 340));
        assertEquals(Color.GRAY, print.getPixel(540, 340));
        assertEquals(Color.BLUE, print.getPixel(1000, 340));
        Bitmap stage = Bitmap.createBitmap(1080, print.getHeight(), Bitmap.Config.ARGB_8888);
        new DisplayFrame().draw(new Canvas(stage), 1080, stage.getHeight(), item, photo,
            ArtworkRenderer.PHOTO_OK, 0, 0, DisplayFrame.COTTON, false);
        assertTrue(stage.sameAs(print));
        item.note = "不同手记";
        assertTrue(print.sameAs(ShareDesign.restore(design.save()).render(item, photo, 1080)));
    }

    public void testCottonBorderDoesNotCoverOutermostPhotoPixels() {
        Bitmap photo = Bitmap.createBitmap(992, 662, Bitmap.Config.ARGB_8888);
        photo.eraseColor(Color.WHITE);
        Item item = Item.newPhoto("边缘", "", Item.MATERIAL_GOLD, "landscape.jpg");
        Bitmap print = ShareDesign.face(DisplayFrame.COTTON, 0, false, 0).render(item, photo, 1080);
        assertEquals(Color.WHITE, print.getPixel(44, 375));
        assertEquals(Color.WHITE, print.getPixel(1035, 375));
        assertEquals(Color.WHITE, print.getPixel(540, 44));
        assertEquals(Color.WHITE, print.getPixel(540, 705));
        assertEquals(Color.WHITE, print.getPixel(44, 44));
        assertEquals(Color.WHITE, print.getPixel(1035, 705));
    }

    public void testCottonLightStaysOnPaperForWideSquareAndTallPhotos() {
        Item item = Item.newPhoto("耳语", "", Item.MATERIAL_MIST, "portrait.jpg");
        DisplayFrame display = new DisplayFrame();
        for (int width : new int[]{50, 400, 3200}) {
            Bitmap photo = Bitmap.createBitmap(width, 400, Bitmap.Config.ARGB_8888);
            photo.eraseColor(Color.DKGRAY);
            int height = PrintFace.height(DisplayFrame.COTTON, photo) / 2;
            Bitmap left = Bitmap.createBitmap(540, height, Bitmap.Config.ARGB_8888);
            Bitmap right = Bitmap.createBitmap(540, height, Bitmap.Config.ARGB_8888);
            display.draw(new Canvas(left), 540, height, item, photo, 0, -6, 0, DisplayFrame.COTTON, false);
            display.draw(new Canvas(right), 540, height, item, photo, 0, 6, 0, DisplayFrame.COTTON, false);
            assertFalse(left.sameAs(right));
            assertEquals(Color.DKGRAY, left.getPixel(270, height / 2 - 25));
            assertEquals(Color.DKGRAY, right.getPixel(270, height / 2 - 25));
            assertEquals(255, Color.alpha(left.getPixel(0, 0)));
            photo.recycle();
            left.recycle();
            right.recycle();
        }
    }

    public void testMoonLightMovesWithoutTintingPortrait() {
        Bitmap photo = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888);
        photo.eraseColor(Color.rgb(72, 55, 48));
        Item item = Item.newPhoto("入夜以后，潮汐带着落日的余温\n沿漫长的海岸线，一直走到灯塔亮起",
            "", Item.MATERIAL_SEA, "portrait.jpg");
        DisplayFrame frame = new DisplayFrame();
        Bitmap first = Bitmap.createBitmap(540, 750, Bitmap.Config.ARGB_8888);
        Bitmap last = Bitmap.createBitmap(540, 750, Bitmap.Config.ARGB_8888);
        frame.draw(new Canvas(first), 540, 750, item, photo, 0, -7, 0, DisplayFrame.MOON, false);
        frame.draw(new Canvas(last), 540, 750, item, photo, 0, 7, 0, DisplayFrame.MOON, false);
        assertFalse(first.sameAs(last));
        assertEquals(photo.getPixel(100, 100), first.getPixel(270, 375));
        assertEquals(first.getPixel(270, 375), last.getPixel(270, 375));
    }

    public void testBadgeBaseAndOriginalFaceHaveNoFoil() {
        Item item = Item.newPhoto("测试", "", 0, "portrait.jpg");
        Bitmap photo = Bitmap.createBitmap(100, 150, Bitmap.Config.ARGB_8888);
        photo.eraseColor(Color.DKGRAY);
        Bitmap badge = ArtworkRenderer.badgeBase(240, item, photo);
        assertEquals(Color.DKGRAY, badge.getPixel(120, 100));
        ShareDesign face = ShareDesign.face(DisplayFrame.MOON, DisplayFrame.LAMP_CANDLE, true, 1440);
        Bitmap result = ShareDesign.restore(face.save()).render(item, photo, 540);
        assertEquals(720, result.getHeight());
        assertEquals(Color.DKGRAY, result.getPixel(270, 360));
        assertEquals(Ui.CARD, result.getPixel(5, 5));
    }
}
