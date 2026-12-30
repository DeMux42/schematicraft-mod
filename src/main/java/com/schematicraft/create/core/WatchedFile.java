package com.schematicraft.create.core;

import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

public final class WatchedFile {
    static final long INTERVAL_MS = 500;

    private final BooleanSupplier probe;
    private final Executor worker;
    private final Executor clientThread;
    private final LongSupplier clock;
    private boolean present = true;
    private boolean probing;
    private long nextProbeAt;

    public WatchedFile(BooleanSupplier probe, Executor worker, Executor clientThread,
                       LongSupplier clock) {
        this.probe = probe;
        this.worker = worker;
        this.clientThread = clientThread;
        this.clock = clock;
        this.nextProbeAt = clock.getAsLong();
    }

    public boolean isPresent() {
        long now = clock.getAsLong();
        if (!probing && now >= nextProbeAt) {
            probing = true;
            nextProbeAt = now + INTERVAL_MS;
            worker.execute(this::probe);
        }
        return present;
    }

    private void probe() {
        boolean found = false;
        try {
            found = probe.getAsBoolean();
        } finally {
            boolean result = found;
            clientThread.execute(() -> {
                present = result;
                probing = false;
            });
        }
    }
}
