package com.liulichaoxi.earthscore.logistics;

import com.liulichaoxi.earthscore.machine.MachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Coordinates live for one tick. Capabilities are always obtained at transfer time. */
final class PipeTopology {
    private static final int MAX_CONDUITS = 128;
    static final int MAX_CACHED_CONDUITS = 8192;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Map<ServerLevel, PipeTopology> LEVELS = new WeakHashMap<>();

    record Endpoint(BlockPos pos, Direction side) {}

    record Network(BlockPos leader, List<Endpoint> endpoints, List<BlockPos> pipes) {}

    private final long tick;
    // Missing entries are unexplored. An empty result marks a known oversized component.
    private final Map<BlockPos, Optional<Network>> visited = new HashMap<>();

    private PipeTopology(long tick) {
        this.tick = tick;
    }

    static void invalidate(ServerLevel level) {
        LEVELS.remove(level);
    }

    static Optional<Network> discover(MachineBlockEntity origin) {
        var level = origin.serverLevel();
        var topology = LEVELS.get(level);
        if (topology == null || topology.tick != level.getGameTime()) {
            topology = new PipeTopology(level.getGameTime());
            LEVELS.put(level, topology);
        }
        var known = topology.visited.get(origin.getBlockPos());
        return known != null ? known : topology.explore(origin);
    }

    private Optional<Network> explore(MachineBlockEntity origin) {
        var level = origin.serverLevel();
        var kind = origin.kind();
        var pipes = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        var endpoints = new ArrayList<Endpoint>();
        BlockPos leader = origin.getBlockPos();
        queue.add(leader);
        pipes.add(leader);
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            for (var direction : DIRECTIONS) {
                var next = pos.relative(direction);
                if (pipes.contains(next) || !level.isLoaded(next)) continue;
                if (level.getBlockEntity(next) instanceof MachineBlockEntity m
                        && m.kind() == kind) {
                    pipes.add(next);
                    var known = visited.get(next);
                    if (pipes.size() > MAX_CONDUITS || known != null && known.isEmpty()) {
                        return remember(pipes, Optional.empty());
                    }
                    if (next.asLong() < leader.asLong()) leader = next;
                    queue.add(next);
                } else {
                    // A position and face uniquely determine the adjacent pipe.
                    endpoints.add(new Endpoint(next, direction.getOpposite()));
                }
            }
        }
        // Chunk ticker order may change. Keep scheduling stable across different discovery origins.
        endpoints.sort(Comparator.comparing(Endpoint::pos).thenComparing(Endpoint::side));
        var result = new Network(leader, List.copyOf(endpoints), List.copyOf(pipes));
        return remember(pipes, Optional.of(result));
    }

    private Optional<Network> remember(Iterable<BlockPos> pipes, Optional<Network> result) {
        for (var pos : pipes) {
            if (visited.size() >= MAX_CACHED_CONDUITS) break;
            visited.put(pos, result);
        }
        return result;
    }
}
