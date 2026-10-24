"""Run the actual Java motion classes without Android SDK or a device."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / 'android/app/src/main/java/com/lumora/app'
HARNESS = '''package com.lumora.app;
public final class PhysicsCheck {
    static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        CoinMotion coin = new CoinMotion(); coin.reset(480, 640); coin.flick(480, 640);
        boolean bounced = false;
        for (int i = 0; i < 10000; i++) {
            if (i % 157 == 0) coin.flick(480, 640);
            bounced |= coin.step(1f / 60, 480, 640, 120);
            require(Float.isFinite(coin.x + coin.y + coin.yaw), "non-finite coin state");
            require(coin.x >= 120 && coin.x <= 360, "coin escaped horizontally");
            require(coin.y >= 120 && coin.y <= 424.01f, "coin escaped vertically");
        }
        require(bounced, "elastic coin never bounced");
        coin.reset(480, 640); int lateImpacts = 0;
        for (int i = 0; i < 1500; i++) { boolean hit = coin.step(.033f, 480, 640, 120); if (i > 1200 && hit) lateImpacts++; }
        require(lateImpacts == 0, "resting coin keeps producing impacts/sound");
        LiquidMotion first = new LiquidMotion(), second = new LiquidMotion();
        for (int i = 0; i < 10000; i++) {
            float tilt = (float) Math.sin(i * .07);
            if (i % 13 == 0) { first.shake(tilt); second.shake(tilt); }
            first.step(.033f, tilt); second.step(.033f, tilt);
            for (int p = 0; p < LiquidMotion.COUNT; p++) {
                require(Float.isFinite(first.x[p] + first.y[p]), "non-finite glitter");
                require(Math.abs(first.x[p]) <= .861f && Math.abs(first.y[p]) <= .841f, "glitter escaped");
                require(first.x[p] == second.x[p] && first.y[p] == second.y[p], "unstable deterministic state");
            }
        }
        first.settle(); require(first.energy == 0, "rest did not stop stirring");
        float before = first.x[0]; first.step(Float.NaN, 0); require(before == first.x[0], "NaN frame corrupted liquid");
        coin.step(Float.NaN, 480, 640, 120); require(Float.isFinite(coin.x + coin.y), "NaN frame corrupted coin");
        System.out.println("PASS: 10000 coin + 10000 liquid frames, bounce, bounds, determinism, rest and invalid-frame guards");
    }
}
'''


def main():
    homes = [Path(os.environ.get('JAVA_HOME', '.')), Path.home() / '.jdks/azul-17.0.9']
    javac = next((str(p) for home in homes for p in (home / 'bin/javac.exe', home / 'javac.exe') if p.is_file()), shutil.which('javac'))
    if not javac:
        raise SystemExit('JDK 17+ is required')
    java = str(Path(javac).with_name('java.exe' if os.name == 'nt' else 'java'))
    with tempfile.TemporaryDirectory(prefix='lumora-motion-check-') as folder:
        harness = Path(folder) / 'PhysicsCheck.java'
        harness.write_text(HARNESS, encoding='utf-8')
        subprocess.run([javac, '--release', '17', '-d', folder, str(JAVA / 'CoinMotion.java'), str(JAVA / 'LiquidMotion.java'), str(harness)], check=True)
        subprocess.run([java, '-cp', folder, 'com.lumora.app.PhysicsCheck'], check=True)


if __name__ == '__main__':
    main()
