package com.schematicraft.bg2addon.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ServerOperationLimits {

    public static final int MAX_BLOCKS = 512_000;

    public static final int MAX_SERIALIZED_BYTES = 2 * 1024 * 1024;

    private static final long MIN_INTERVAL_MS = 500L;

    private static final int MAX_OPS_PER_WINDOW = 20;
    private static final long WINDOW_MS = 60_000L;

    private static final int MAX_TRACKED_PLAYERS = 512;

    private static final Map<UUID, Deque<Long>> HISTORY = new ConcurrentHashMap<>();

    private ServerOperationLimits() {}

    public static boolean allowOperation(UUID playerId) {
        if (playerId == null) {
            return false;
        }

        long now = System.currentTimeMillis();
        Deque<Long> timestamps = HISTORY.computeIfAbsent(playerId, id -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }

            Long last = timestamps.peekLast();
            if (last != null && now - last < MIN_INTERVAL_MS) {
                return false;
            }

            if (timestamps.size() >= MAX_OPS_PER_WINDOW) {
                return false;
            }

            timestamps.addLast(now);
        }

        pruneIfLarge(now);
        return true;
    }

    public static void forget(UUID playerId) {
        if (playerId != null) {
            HISTORY.remove(playerId);
        }
    }

    public static int serializedSize(CompoundTag tag) throws IOException {
        CountingOutputStream counter = new CountingOutputStream();
        try (DataOutputStream out = new DataOutputStream(counter)) {
            NbtIo.write(tag, out);
        }
        return counter.count();
    }

    public static boolean isWithinSizeLimit(CompoundTag tag) {
        try {
            return serializedSize(tag) <= MAX_SERIALIZED_BYTES;
        } catch (IOException e) {
            return false;
        }
    }

    private static void pruneIfLarge(long now) {
        if (HISTORY.size() <= MAX_TRACKED_PLAYERS) {
            return;
        }
        Iterator<Map.Entry<UUID, Deque<Long>>> it = HISTORY.entrySet().iterator();
        while (it.hasNext()) {
            Deque<Long> timestamps = it.next().getValue();
            boolean stale;
            synchronized (timestamps) {
                Long last = timestamps.peekLast();
                stale = last == null || now - last > WINDOW_MS;
            }
            if (stale) {
                it.remove();
            }
        }
    }

    private static final class CountingOutputStream extends OutputStream {
        private int count;

        int count() {
            return count;
        }

        @Override
        public void write(int b) {
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) {
            count += len;
        }
    }
}
