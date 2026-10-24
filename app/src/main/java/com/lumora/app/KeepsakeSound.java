package com.lumora.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Quiet synthesized glass/wood/metal transients. User gestures only; follows silent mode. */
final class KeepsakeSound implements AutoCloseable {
    private final SoundPool pool;
    private final Context context;
    private final java.util.Set<Integer> ready = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final int[] ids = new int[3];
    private volatile boolean closed;
    private long lastPlay;
    boolean enabled;

    KeepsakeSound(Context c, boolean enabled) {
        context = c.getApplicationContext(); this.enabled = enabled;
        pool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener((p, id, status) -> { if (status == 0 && !closed) ready.add(id); });
        AppState.get(c).io().execute(() -> {
            try {
                File folder = new File(context.getCacheDir(), "keepsake-timbres-v1");
                if (!folder.isDirectory() && !folder.mkdirs()) return;
                for (int i = 0; i < 3; i++) {
                    File file = new File(folder, "tone-" + i + ".wav");
                    if (!file.isFile()) try (FileOutputStream out = new FileOutputStream(file)) { out.write(wav(i)); }
                    synchronized (this) { if (closed) return; ids[i] = pool.load(file.getAbsolutePath(), 1); }
                }
            } catch (Exception ignored) { /* Audio is optional; visual interaction remains usable. */ }
        });
    }

    static byte[] wav(int kind) {
        int rate = 22050, count = rate / 5;
        ByteBuffer b = ByteBuffer.allocate(44 + count * 2).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + count * 2);
        b.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1);
        b.putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(count * 2);
        double frequency = kind == 0 ? 740 : kind == 1 ? 330 : 1080;
        for (int i = 0; i < count; i++) {
            double t = i / (double) rate;
            double envelope = Math.min(1, t / .003) * Math.exp(-(kind == 1 ? 28 : 19) * t)
                * Math.min(1, (count - i) / (rate * .025));
            double tone = Math.sin(2 * Math.PI * frequency * t) * .65
                + Math.sin(2 * Math.PI * frequency * 2.76 * t) * .22
                + Math.sin(2 * Math.PI * frequency * 4.07 * t) * .13;
            b.putShort((short) (tone * envelope * 11000));
        }
        return b.array();
    }

    synchronized void play(int kind) {
        if (closed || !enabled || SystemClock.uptimeMillis() - lastPlay < 130) return;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL
            || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) return;
        int id = ids[Math.floorMod(kind, ids.length)];
        if (!ready.contains(id)) return;
        lastPlay = SystemClock.uptimeMillis();
        pool.play(id, .22f, .22f, 1, 0, 1);
    }

    @Override public synchronized void close() { closed = true; ready.clear(); pool.release(); }
}
