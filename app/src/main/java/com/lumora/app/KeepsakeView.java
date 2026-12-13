package com.lumora.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** A lifecycle-bound native interactive room. Thumbnails and simulation state are ephemeral. */
final class KeepsakeView extends View implements SensorEventListener {
    static final int SHELF = 0, COIN = 1, RESIN = 2;
    private final KeepsakeRenderer renderer = new KeepsakeRenderer();
    private final LiquidMotion liquid = new LiquidMotion();
    final CoinMotion coin = new CoinMotion();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Bitmap> art = new ArrayList<>();
    private final GestureDetector gestures;
    private RadialGradient velvet;
    private SensorManager sensors;
    private boolean registered, active, dragging, released, pressed, soundArmed;
    private float downX, downY, lastX, lastY, pitch = -10, yaw, phase, tilt;
    private long lastFrame, lastMove;
    private int mode, shape, colorA, colorB, selected;
    private KeepsakeSound sound;
    private String selectedTitle = "";

    KeepsakeView(Context c) {
        super(c); setClickable(true); setFocusable(true);
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (mode == SHELF && !art.isEmpty()) {
                    int cols = art.size() <= 3 ? art.size() : 3, rows = (art.size() + cols - 1) / cols;
                    selected = Math.min(art.size() - 1, Math.max(0, (int) (e.getY() / Math.max(1, getHeight() / rows)) * cols
                        + (int) (e.getX() / Math.max(1, getWidth() / cols))));
                }
                performClick(); return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) { flip(); return true; }
            @Override public void onLongPress(MotionEvent e) { if (mode == RESIN) settle(); else flip(); }
        });
    }

    void setSound(KeepsakeSound value) { sound = value; }
    void configure(int mode, int shape, int a, int b) {
        this.mode = Math.max(0, Math.min(2, mode)); this.shape = Math.max(0, Math.min(KeepsakeRenderer.SHAPES.length - 1, shape));
        colorA = a; colorB = b; pitch = -10; yaw = 0;
        soundArmed = false;
        coin.reset(getWidth(), getHeight()); updateSensor();
        setContentDescription((mode == SHELF ? "圆形徽章展示架，轻触选择与转动" : mode == COIN
            ? "弹性徽章，轻触弹起，拖动抛掷，双击翻看背扣" : "琉光流麻，拖动搅动，倾斜流动，长按静置")
            + "。当前藏品：" + selectedTitle);
        invalidate();
    }

    void setArtwork(List<Bitmap> images, String title) {
        art.clear(); art.addAll(images); selected = 0; selectedTitle = title;
        configure(mode, shape, colorA, colorB);
    }

    void setColors(int a, int b) { colorA = a; colorB = b; invalidate(); }
    void setActive(boolean value) { active = value; if (!value) { soundArmed = pressed = dragging = false; } lastFrame = 0; updateSensor(); if (value) invalidate(); }
    void release() { released = true; setActive(false); art.clear(); }
    void nudge() {
        if (released) return;
        soundArmed = true;
        if (mode == COIN) coin.flick(getWidth(), getHeight());
        else if (mode == RESIN) liquid.shake(tilt < 0 ? -1 : 1);
        else { phase += .85f; yaw += 24; }
        if (sound != null) sound.play(mode);
        Ui.haptic(getContext(), this); invalidate();
    }
    void flip() { coin.spin += 420; yaw += 180; if (sound != null) sound.play(0); invalidate(); }
    void settle() {
        coin.reset(getWidth(), getHeight());
        coin.y = getHeight() * .85f - Math.min(getWidth() * .33f, getHeight() * .29f);
        liquid.settle(); pitch = -10; yaw = tilt = 0; invalidate();
        soundArmed = false;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        coin.reset(w, h);
        if (w > 0 && h > 0) velvet = new RadialGradient(w * .35f, h * .2f, Math.max(w, h),
            0xff32495f, 0xff101c2b, Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight(); if (w <= 0 || h <= 0) return;
        boolean animate = active && Ui.animationsEnabled(getContext());
        long now = android.os.SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(.04f, (now - lastFrame) / 1000f); lastFrame = now;
        if (animate) { phase += dt; liquid.step(dt, tilt); }
        paint.setShader(velvet);
        c.drawRoundRect(0, 0, w, h, Ui.dp(getContext(), 22), Ui.dp(getContext(), 22), paint); paint.setShader(null);
        // A slow constellation on the velvet, without flashing or full-screen luminance changes.
        for (int i = 0; i < 28; i++) {
            float x = w * ((i * 37 % 101) / 101f), y = h * ((i * 61 % 97) / 97f);
            paint.setColor(0x35e1cca2); c.drawCircle(x, y, (i % 3 + 1) * .55f, paint);
        }
        if (!art.isEmpty()) {
            if (mode == SHELF) renderer.shelf(c, w, h, art, selected, phase + yaw / 20);
            else {
                float r = Math.min(w * .33f, h * .29f);
                if (mode == COIN && animate && !pressed && coin.step(dt, w, h, r) && sound != null && soundArmed) sound.play(1);
                float cx = mode == COIN ? coin.x : w * .5f, cy = mode == COIN ? coin.y : h * .48f;
                c.save();
                c.scale(1 + coin.squash * .6f, 1 - coin.squash, cx, cy);
                renderer.badge(c, cx, cy, r, shape, art.get(Math.min(selected, art.size() - 1)),
                    pitch, yaw + coin.yaw, phase, mode == RESIN, colorA, colorB, liquid);
                c.restore();
            }
        } else {
            paint.setColor(Ui.PAPER); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(Ui.dp(getContext(), 14));
            c.drawText("正在为藏品安放光影…", w / 2f, h / 2f, paint);
        }
        if (animate && isShown()) postInvalidateDelayed(33);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        gestures.onTouchEvent(e);
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                pressed = true; if (mode == COIN) coin.squash = .10f;
                downX = lastX = x; downY = lastY = y; lastMove = e.getEventTime(); dragging = false; return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(x - downX, y - downY) > Ui.dp(getContext(), 7)) dragging = true;
                if (dragging) {
                    soundArmed = true;
                    float dx = x - lastX, dy = y - lastY;
                    float dt = Math.max(.008f, (e.getEventTime() - lastMove) / 1000f);
                    yaw += dx * .55f; pitch = Math.max(-55, Math.min(55, pitch - dy * .25f));
                    tilt = Math.max(-1, Math.min(1, (x / Math.max(1, getWidth()) - .5f) * 2));
                    if (mode == COIN) {
                        float r = Math.min(getWidth() * .33f, getHeight() * .29f);
                        coin.x = Math.max(r, Math.min(getWidth() - r, x));
                        coin.y = Math.max(r, Math.min(getHeight() * .85f - r, y));
                        coin.vx = Math.max(-900, Math.min(900, dx / dt)); coin.vy = Math.max(-1000, Math.min(1000, dy / dt));
                    } else if (mode == RESIN) liquid.shake(dx < 0 ? -.08f : .08f);
                    lastX = x; lastY = y; lastMove = e.getEventTime(); invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) coin.vx = coin.vy = 0;
                if (dragging && sound != null && e.getActionMasked() == MotionEvent.ACTION_UP) sound.play(mode);
                dragging = false; pressed = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                invalidate(); return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); nudge(); return true; }
    private void updateSensor() {
        if (sensors == null) sensors = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        if (sensors == null) return;
        boolean needed = active && isAttachedToWindow() && getWindowVisibility() == VISIBLE && mode == RESIN
            && Settings.tiltEnabled(getContext()) && Ui.animationsEnabled(getContext());
        if (needed && !registered) {
            Sensor sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (sensor != null) registered = sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI);
        } else if (!needed && registered) { sensors.unregisterListener(this); registered = false; }
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); updateSensor(); }
    @Override protected void onDetachedFromWindow() { setActive(false); super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int visibility) { super.onWindowVisibilityChanged(visibility); updateSensor(); }
    @Override public void onSensorChanged(SensorEvent e) { tilt += (Math.max(-1, Math.min(1, -e.values[0] / 5)) - tilt) * .15f; }
    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }
}
