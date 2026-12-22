package collider.patch;

import collider.web.Png;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Test del decodificador PNG sobre los assets reales del juego. */
public final class TestPng {
    public static void main(String[] args) throws Exception {
        Path dir = Paths.get(args.length > 0 ? args[0] : "/home/z/my-project/j2me_src/game");
        List<Path> files = new ArrayList<>();
        try (var stream = Files.walk(dir)) {
            stream.filter(p -> p.toString().endsWith(".png")).forEach(files::add);
        }
        int ok = 0, fail = 0;
        long t0 = System.currentTimeMillis();
        for (Path p : files) {
            byte[] data = Files.readAllBytes(p);
            try {
                int[] px = Png.decode(data);
                int w = Png.widthOf(data);
                int h = px.length / w;
                // verificación básica de píxeles: que exista algún píxel no negro
                int colored = 0;
                for (int i = 0; i < px.length; i += Math.max(1, px.length / 5000)) {
                    if ((px[i] & 0xFFFFFF) != 0) colored++;
                }
                if (h <= 0) throw new RuntimeException("altura 0");
                ok++;
                if (colored == 0) System.out.println("[warn] todo negro: " + p.getFileName()
                        + " " + w + "x" + h);
            } catch (Exception e) {
                fail++;
                System.out.println("[FAIL] " + dir.relativize(p) + ": " + e);
            }
        }
        long dt = System.currentTimeMillis() - t0;
        System.out.println("PNG decodificados OK=" + ok + " FAIL=" + fail
                + " en " + dt + " ms (" + files.size() + " archivos)");
        if (fail > 0) System.exit(1);
    }
}
