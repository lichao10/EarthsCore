package com.liulichaoxi.earthscore.logistics;

import com.liulichaoxi.earthscore.logistics.PipeTopology.Endpoint;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Scheduling state contains no live capabilities, level references or cargo. */
final class PipeSchedule {
    private static final long IDLE_TICKS = 1200;
    private static final Map<ServerLevel, LinkedHashMap<BlockPos, PipeSchedule>> LEVELS =
            new WeakHashMap<>();

    private final List<Endpoint> endpoints;
    private final int[] nextSlot;
    private long lastSeen;
    private int nextSource;
    private int nextSink;

    private PipeSchedule(List<Endpoint> endpoints) {
        this.endpoints = List.copyOf(endpoints);
        this.nextSlot = new int[endpoints.size()];
    }

    static PipeSchedule current(ServerLevel level, BlockPos leader, List<Endpoint> endpoints) {
        var rows = LEVELS.computeIfAbsent(level, unused -> new LinkedHashMap<>(16, .75f, true));
        long now = level.getGameTime();
        // Access order is also last-seen order, so a healthy network only checks the oldest row.
        while (!rows.isEmpty()) {
            long age = now - rows.firstEntry().getValue().lastSeen;
            if (age >= 0 && age <= IDLE_TICKS) break;
            rows.pollFirstEntry();
        }
        var cursor = rows.get(leader);
        if (cursor == null || !cursor.endpoints.equals(endpoints)) {
            var replacement = new PipeSchedule(endpoints);
            if (cursor != null) replacement.resume(cursor);
            if (cursor == null && rows.size() >= PipeTopology.MAX_CACHED_CONDUITS)
                rows.pollFirstEntry();
            rows.put(leader, replacement);
            cursor = replacement;
        }
        cursor.lastSeen = now;
        return cursor;
    }

    private void resume(PipeSchedule previous) {
        Map<Endpoint, Integer> indexes = new HashMap<>();
        for (int i = 0; i < endpoints.size(); i++) indexes.put(endpoints.get(i), i);
        for (int i = 0; i < previous.endpoints.size(); i++) {
            var mapped = indexes.get(previous.endpoints.get(i));
            if (mapped != null) nextSlot[mapped] = previous.nextSlot[i];
        }
        nextSource = previous.nextSurvivor(previous.nextSource, indexes);
        nextSink = previous.nextSurvivor(previous.nextSink, indexes);
    }

    private int nextSurvivor(int start, Map<Endpoint, Integer> indexes) {
        for (int i = 0; i < endpoints.size(); i++) {
            var mapped = indexes.get(endpoints.get((start + i) % endpoints.size()));
            if (mapped != null) return mapped;
        }
        return 0;
    }

    int source(int offset) {
        return (nextSource + offset) % endpoints.size();
    }

    int sink(int offset) {
        return (nextSink + offset) % endpoints.size();
    }

    int slot(int source, int offset, int slots) {
        return (nextSlot[source] + offset) % slots;
    }

    void movedItem(int source, int slot, int slots, int sink) {
        nextSource = (source + 1) % endpoints.size();
        nextSlot[source] = (slot + 1) % slots;
        nextSink = (sink + 1) % endpoints.size();
    }

    int firstPair() {
        return nextSource * endpoints.size() + nextSink;
    }

    void movedFluid(int source, int sink) {
        nextSink = (sink + 1) % endpoints.size();
        nextSource = nextSink == 0 ? (source + 1) % endpoints.size() : source;
    }
}
