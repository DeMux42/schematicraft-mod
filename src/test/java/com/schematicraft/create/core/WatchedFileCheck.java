package com.schematicraft.create.core;

import com.schematicraft.Checks;

import java.util.ArrayDeque;
import java.util.Queue;

public final class WatchedFileCheck {
    private static final Checks CHECKS = new Checks("WatchedFileCheck");
    private static final int FRAMES = 100;

    private static final class Bench {
        private final Queue<Runnable> worker = new ArrayDeque<>();
        private final Queue<Runnable> clientThread = new ArrayDeque<>();
        private boolean exists = true;
        private boolean broken;
        private int probes;
        private long now = 1_000;
        private final WatchedFile file = new WatchedFile(this::probe,
                worker::add, clientThread::add, () -> now);

        private boolean probe() {
            probes++;
            if (broken) throw new IllegalStateException("disk gone");
            return exists;
        }

        private boolean draw(int frames) {
            boolean shown = false;
            for (int frame = 0; frame < frames; frame++) shown = file.isPresent();
            return shown;
        }

        private void answer() {
            while (!worker.isEmpty()) {
                try {
                    worker.remove().run();
                } catch (IllegalStateException expected) {
                    CHECKS.eq("only the broken probe throws", true, broken);
                }
            }
            while (!clientThread.isEmpty()) clientThread.remove().run();
        }
    }

    public static void main(String[] args) {
        drawingNeverTouchesTheDisk();
        probesAreBounded();
        changesAreNoticed();
        aBrokenProbeIsNotReady();
        CHECKS.finish();
    }

    private static void drawingNeverTouchesTheDisk() {
        Bench bench = new Bench();
        CHECKS.eq("a file just picked is ready", true, bench.draw(FRAMES));
        CHECKS.eq("no probe on the drawing thread", 0, bench.probes);
        CHECKS.eq("one probe is queued", 1, bench.worker.size());
        bench.now += 60_000;
        bench.draw(FRAMES);
        CHECKS.eq("a slow disk queues no more", 1, bench.worker.size());
    }

    private static void probesAreBounded() {
        Bench bench = new Bench();
        for (int second = 0; second < 10; second++) {
            for (int frame = 0; frame < FRAMES; frame++) {
                bench.draw(3);
                bench.answer();
                bench.now += 1_000 / FRAMES;
            }
        }
        CHECKS.eq("two probes a second", 20, bench.probes);
        bench.now += 3_600_000;
        CHECKS.eq("no probes while nothing asks", 20, bench.probes);
    }

    private static void changesAreNoticed() {
        Bench bench = new Bench();
        bench.exists = false;
        bench.draw(1);
        bench.worker.remove().run();
        CHECKS.eq("the answer waits for the client thread", true, bench.draw(1));
        bench.answer();
        CHECKS.eq("a deleted file is noticed", false, bench.draw(1));
        bench.exists = true;
        bench.now += WatchedFile.INTERVAL_MS;
        bench.draw(1);
        bench.answer();
        CHECKS.eq("a file put back is noticed", true, bench.draw(1));
    }

    private static void aBrokenProbeIsNotReady() {
        Bench bench = new Bench();
        bench.broken = true;
        bench.draw(1);
        bench.answer();
        CHECKS.eq("a broken probe is not ready", false, bench.draw(1));
        bench.broken = false;
        bench.now += WatchedFile.INTERVAL_MS;
        bench.draw(1);
        bench.answer();
        CHECKS.eq("and is tried again", true, bench.draw(1));
    }
}
