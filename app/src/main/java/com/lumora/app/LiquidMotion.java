package com.lumora.app;

/** Small, bounded viscous particle simulation. No collection state or device resources. */
final class LiquidMotion {
    static final int COUNT = 72;
    final float[] x = new float[COUNT], y = new float[COUNT];
    private final float[] vx = new float[COUNT], vy = new float[COUNT];
    float wave, energy, surfaceTilt;

    LiquidMotion() {
        java.util.Random random = new java.util.Random(3047);
        for (int i = 0; i < COUNT; i++) {
            x[i] = random.nextFloat() * 1.56f - .78f;
            y[i] = random.nextFloat() * 1.45f - .65f;
        }
    }

    void shake(float direction) {
        energy = 1;
        for (int i = 0; i < COUNT; i++) {
            vx[i] = Math.max(-3, Math.min(3, vx[i] + direction * (.8f + (i % 7) * .15f)));
            vy[i] = Math.max(-3, vy[i] - .9f - (i % 5) * .22f);
        }
    }

    void settle() { energy = 0; java.util.Arrays.fill(vx, 0); java.util.Arrays.fill(vy, 0); }

    void step(float seconds, float tilt) {
        float dt = Math.max(0, Math.min(.04f, seconds));
        if (!Float.isFinite(dt) || !Float.isFinite(tilt)) return;
        float damping = (float) Math.exp(-2.5f * dt);
        wave += dt * (1.2f + energy * 3);
        energy *= (float) Math.exp(-1.6f * dt);
        surfaceTilt += (Math.max(-1, Math.min(1, tilt)) - surfaceTilt) * Math.min(1, dt * 3);
        for (int i = 0; i < COUNT; i++) {
            vx[i] = (vx[i] + (Math.max(-1, Math.min(1, tilt)) * .9f
                + (float) Math.sin(wave * 2 + i) * energy * .7f) * dt) * damping;
            vy[i] = (vy[i] + (.33f + (i % 4) * .08f) * dt) * damping;
            x[i] = Math.max(-.86f, Math.min(.86f, x[i] + vx[i] * dt));
            y[i] = Math.max(-.83f, Math.min(.84f, y[i] + vy[i] * dt));
            if (Math.abs(x[i]) >= .86f) vx[i] *= -.55f;
            if (y[i] >= .84f || y[i] <= -.83f) vy[i] *= -.45f;
            float limit = (float) Math.sqrt(Math.max(.01f, .92f * .92f - y[i] * y[i]));
            if (Math.abs(x[i]) > limit) { x[i] = Math.copySign(limit, x[i]); vx[i] *= -.45f; }
        }
    }
}
