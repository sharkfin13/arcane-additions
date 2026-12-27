package com.arcane.additions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Runs as its own process: waits until the game has closed, then exchanges the old jar for the new one.
 * Uses nothing but the Java standard library.
 */
public final class Swap {
    public static void main(String[] args) throws Exception {
        long game = Long.parseLong(args[0]);
        Path old = Path.of(args[1]);
        Path download = Path.of(args[2]);
        Path target = Path.of(args[3]);
        ProcessHandle.of(game).ifPresent(p -> p.onExit().join());
        // Windows may still hold the file right after closing, so try for a while
        if (!retry(() -> Files.deleteIfExists(old))) return;
        retry(() -> Files.move(download, target, StandardCopyOption.REPLACE_EXISTING));
    }

    private interface Step {
        void run() throws Exception;
    }

    private static boolean retry(Step step) throws InterruptedException {
        for (int i = 0; i < 120; i++) {
            try {
                step.run();
                return true;
            } catch (Exception e) {
                Thread.sleep(500);
            }
        }
        return false;
    }
}
