package com.lumora.app;

/** Elastic coin state kept outside the collection model. */
final class CoinMotion {
    float x, y, vx, vy, yaw, spin, squash;
    void reset(float w, float h) { x = w * .5f; y = h * .40f; vx = vy = spin = yaw = squash = 0; }
    void flick(float w, float h) { vy = -h * .85f; vx += w * .12f; spin += 240; squash = .18f; }
    boolean step(float seconds, float w, float h, float r) {
        if (w <= r * 2 || h <= r * 2 || !Float.isFinite(seconds)) return false;
        float dt = Math.max(0, Math.min(.04f, seconds));
        vy += h * 1.7f * dt; x += vx * dt; y += vy * dt;
        yaw = (yaw + spin * dt) % 360;
        vx *= (float) Math.exp(-.8f * dt); spin *= (float) Math.exp(-1.1f * dt);
        squash *= (float) Math.exp(-9 * dt);
        float floor = h * .85f - r;
        boolean impact = false;
        if (y > floor) {
            y = floor;
            if (vy > Math.max(65, h * .12f)) { impact = true; squash = Math.min(.25f, vy / h * .15f); vy *= -.72f; }
            else vy = 0;
        }
        if (y < r) { y = r; vy = Math.abs(vy) * .7f; }
        if (x < r || x > w - r) { x = Math.max(r, Math.min(w - r, x)); vx *= -.76f; impact = true; }
        return impact;
    }
}
