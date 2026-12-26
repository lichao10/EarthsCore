package com.liulichaoxi.earthscore.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Live horizontal-rig queries, including pending block entities in loaded chunks. */
final class MachineNeighbors {
    private MachineNeighbors() {}

    static Optional<MachineBlockEntity> nearest(
            MachineBlockEntity host, MachineKind kind, int radius) {
        return candidates(host, radius, kind::equals).stream().min(byDistance(host));
    }

    static List<MachineBlockEntity> all(MachineBlockEntity host, MachineKind kind, int radius) {
        var result = candidates(host, radius, kind::equals);
        result.sort(byDistance(host));
        return result;
    }

    static List<MachineBlockEntity> wells(MachineBlockEntity host, int radius) {
        var result = candidates(host, radius, MachineKind::wellhead);
        result.sort(byDistance(host));
        return result;
    }

    // Preserve the original wellhead priority and the X-fastest order of BlockPos.betweenClosed.
    private static Comparator<MachineBlockEntity> byDistance(MachineBlockEntity host) {
        BlockPos center = host.getBlockPos();
        return Comparator.comparingDouble((MachineBlockEntity m) -> m.getBlockPos().distSqr(center))
                .thenComparing(MachineBlockEntity::kind)
                .thenComparingInt(m -> m.getBlockPos().getZ())
                .thenComparingInt(m -> m.getBlockPos().getY())
                .thenComparingInt(m -> m.getBlockPos().getX());
    }

    private static List<MachineBlockEntity> candidates(
            MachineBlockEntity host, int radius, Predicate<MachineKind> matches) {
        BlockPos center = host.getBlockPos();
        var source = host.getLevel().getChunkSource();
        int minX = SectionPos.blockToSectionCoord(center.getX() - radius);
        int maxX = SectionPos.blockToSectionCoord(center.getX() + radius);
        int minZ = SectionPos.blockToSectionCoord(center.getZ() - radius);
        int maxZ = SectionPos.blockToSectionCoord(center.getZ() + radius);
        var result = new ArrayList<MachineBlockEntity>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                var chunk = source.getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                    if (Math.abs(pos.getY() - center.getY()) > 2
                            || Math.abs(pos.getX() - center.getX()) > radius
                            || Math.abs(pos.getZ() - center.getZ()) > radius) continue;
                    if (chunk.getBlockEntity(pos) instanceof MachineBlockEntity machine
                            && matches.test(machine.kind())) result.add(machine);
                }
            }
        }
        return result;
    }
}
