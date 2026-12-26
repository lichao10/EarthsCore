package com.liulichaoxi.earthscore.logistics;

import com.liulichaoxi.earthscore.logistics.PipeTopology.Endpoint;
import com.liulichaoxi.earthscore.logistics.PipeTopology.Network;
import com.liulichaoxi.earthscore.machine.MachineBlockEntity;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * One transfer budget per loaded network. The pipe with the lowest packed position dispatches it.
 */
public final class PipeNetworks {
    private static final int ENERGY_BUDGET = 32000;
    private static final int FLUID_BATCH = 250;
    private static final long ENERGY_SCALE = 1L << 31;

    private PipeNetworks() {}

    public static void invalidateTopology(ServerLevel level) {
        PipeTopology.invalidate(level);
    }

    /**
     * A single tank that accepts and exports the same stored fluid, rather than a processing
     * input/output.
     */
    public interface FluidBuffer extends IFluidHandler {
        boolean balancesStorage();

        default int protectedAmount() {
            return 0;
        }

        /**
         * Local pipe refill target; standard external fill capabilities retain their full capacity.
         */
        default int pipeFillTarget() {
            return Integer.MAX_VALUE;
        }
    }

    private record Port<T>(Endpoint endpoint, T handler) {
        boolean sameBlock(Port<T> other) {
            return endpoint.pos().equals(other.endpoint.pos());
        }
    }

    // Separate faces can have different roles. Resolve each live wrapper, skipping shared
    // identities.
    private static <T> List<Port<T>> resolve(
            ServerLevel level, Network network, BlockCapability<T, Direction> capability) {
        var ports = new ArrayList<Port<T>>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<T, Boolean>());
        for (var endpoint : network.endpoints()) {
            var handler = level.getCapability(capability, endpoint.pos(), endpoint.side());
            if (handler != null && seen.add(handler)) ports.add(new Port<>(endpoint, handler));
        }
        return ports;
    }

    public static void transfer(MachineBlockEntity origin) {
        var network = PipeTopology.discover(origin).orElse(null);
        if (network == null || !origin.getBlockPos().equals(network.leader())) return;
        var level = origin.serverLevel();
        switch (origin.kind()) {
            case FE_CABLE ->
                    transferEnergy(resolve(level, network, Capabilities.EnergyStorage.BLOCK));
            case FLUID_PIPE ->
                    transferFluid(
                            level,
                            network,
                            resolve(level, network, Capabilities.FluidHandler.BLOCK));
            case ITEM_PIPE ->
                    transferItem(
                            level,
                            network,
                            resolve(level, network, Capabilities.ItemHandler.BLOCK));
            default -> {}
        }
    }

    private static void transferItem(
            ServerLevel level, Network network, List<Port<IItemHandler>> ports) {
        if (ports.size() < 2) return;
        var cursor =
                PipeSchedule.current(
                        level, network.leader(), ports.stream().map(Port::endpoint).toList());
        for (int sourceOffset = 0; sourceOffset < ports.size(); sourceOffset++) {
            int sourceIndex = cursor.source(sourceOffset);
            var source = ports.get(sourceIndex);
            int slots = source.handler().getSlots();
            for (int slotOffset = 0; slotOffset < slots; slotOffset++) {
                int slot = cursor.slot(sourceIndex, slotOffset, slots);
                var available = source.handler().extractItem(slot, 1, true);
                if (available.isEmpty()) continue;
                for (int sinkOffset = 0; sinkOffset < ports.size(); sinkOffset++) {
                    int sinkIndex = cursor.sink(sinkOffset);
                    var sink = ports.get(sinkIndex);
                    if (source.sameBlock(sink)) continue;
                    for (int target = 0; target < sink.handler().getSlots(); target++) {
                        if (!sink.handler().insertItem(target, available, true).isEmpty()) continue;
                        var extracted = source.handler().extractItem(slot, 1, false);
                        if (extracted.isEmpty()) break;
                        var remainder = sink.handler().insertItem(target, extracted, false);
                        if (remainder.isEmpty()) {
                            cursor.movedItem(sourceIndex, slot, slots, sinkIndex);
                        } else {
                            // A neighboring capability may have changed during extraction.
                            // Output-only
                            // slots can refuse a refund, in which case the item stays at its
                            // source.
                            var returned = source.handler().insertItem(slot, remainder, false);
                            if (!returned.isEmpty()) {
                                var pos = source.endpoint().pos();
                                Containers.dropItemStack(
                                        level, pos.getX(), pos.getY(), pos.getZ(), returned);
                            }
                        }
                        return;
                    }
                }
            }
        }
    }

    private static void transferFluid(
            ServerLevel level, Network network, List<Port<IFluidHandler>> ports) {
        int count = ports.size();
        if (count < 2) return;
        var cursor =
                PipeSchedule.current(
                        level, network.leader(), ports.stream().map(Port::endpoint).toList());
        // Traverse the same circular source/sink pairs in rows. One simulation serves all sinks
        // in that row; a non-draining endpoint skips the entire row.
        int pair = cursor.firstPair();
        int end = pair + count * count;
        while (pair < end) {
            int sourceIndex = (pair / count) % count;
            int first = pair % count;
            int limit = Math.min(count, first + end - pair);
            pair += limit - first;
            var source = ports.get(sourceIndex);
            var available = source.handler().drain(FLUID_BATCH, FluidAction.SIMULATE);
            if (available.isEmpty()) continue;
            for (int sinkIndex = first; sinkIndex < limit; sinkIndex++) {
                var sink = ports.get(sinkIndex);
                if (source.sameBlock(sink)) continue;
                int allowed = bufferTransferLimit(source.handler(), sink.handler(), available);
                if (allowed <= 0) continue;
                var offer = available.copyWithAmount(allowed);
                int accepted = sink.handler().fill(offer, FluidAction.SIMULATE);
                if (accepted <= 0) continue;
                offer.setAmount(Math.min(accepted, allowed));
                var drained = source.handler().drain(offer, FluidAction.EXECUTE);
                if (drained.isEmpty()) continue;
                int filled = sink.handler().fill(drained, FluidAction.EXECUTE);
                if (filled < drained.getAmount()) {
                    source.handler()
                            .fill(
                                    drained.copyWithAmount(drained.getAmount() - filled),
                                    FluidAction.EXECUTE);
                }
                if (filled > 0) {
                    cursor.movedFluid(sourceIndex, sinkIndex);
                    for (var pipe : network.pipes()) {
                        if (level.getBlockEntity(pipe) instanceof MachineBlockEntity machine) {
                            machine.showPipeTransfer(drained);
                        }
                    }
                }
                return;
            }
        }
    }

    private static int bufferTransferLimit(
            IFluidHandler source, IFluidHandler sink, FluidStack fluid) {
        int allowed = fluid.getAmount();
        if (sink instanceof FluidBuffer input && sink.getTanks() == 1) {
            int target = Math.min(sink.getTankCapacity(0), input.pipeFillTarget());
            allowed = Math.min(allowed, Math.max(0, target - sink.getFluidInTank(0).getAmount()));
        }
        if (allowed <= 0) return 0;
        if (!(source instanceof FluidBuffer from)
                || !from.balancesStorage()
                || !(sink instanceof FluidBuffer to)
                || !to.balancesStorage()) return allowed;
        if (source.getTanks() != 1 || sink.getTanks() != 1) return 0;
        var sourceFluid = source.getFluidInTank(0);
        var sinkFluid = sink.getFluidInTank(0);
        if (!FluidStack.isSameFluidSameComponents(sourceFluid, fluid)
                || !sinkFluid.isEmpty() && !FluidStack.isSameFluidSameComponents(sinkFluid, fluid))
            return 0;
        int missing =
                Math.min(sink.getTankCapacity(0), to.protectedAmount()) - sinkFluid.getAmount();
        if (missing > 0) return Math.min(allowed, missing);
        return Math.min(
                allowed,
                balanceLimit(
                        sourceFluid.getAmount(),
                        source.getTankCapacity(0),
                        sinkFluid.getAmount(),
                        sink.getTankCapacity(0)));
    }

    // Moving an integral amount up to this limit cannot reverse the fill-ratio difference.
    // Use long cross-products to avoid both int overflow and floating-point rounding.
    private static int balanceLimit(int stored, int capacity, int otherStored, int otherCapacity) {
        if (capacity <= 0 || otherCapacity <= 0) return 0;
        long difference =
                (long) Math.min(capacity, stored) * otherCapacity
                        - (long) Math.min(otherCapacity, otherStored) * capacity;
        return difference <= 0 ? 0 : (int) (difference / ((long) capacity + otherCapacity));
    }

    private static int energyLimit(IEnergyStorage source, IEnergyStorage sink, int request) {
        if (!source.canReceive() || !sink.canExtract()) return request;
        return Math.min(
                request,
                balanceLimit(
                        source.getEnergyStored(),
                        source.getMaxEnergyStored(),
                        sink.getEnergyStored(),
                        sink.getMaxEnergyStored()));
    }

    private record EnergyTarget(IEnergyStorage handler, int stored, int capacity, int limit) {
        int demand(long level) {
            long desired = (long) capacity * level / ENERGY_SCALE;
            return (int) Math.min(limit, Math.max(0, desired - stored));
        }
    }

    private static void transferEnergy(List<Port<IEnergyStorage>> ports) {
        // Generators dispatch before batteries can spend the shared transfer budget.
        ports.sort(Comparator.comparing(port -> port.handler().canReceive()));
        int budget = ENERGY_BUDGET;
        for (var source : ports) {
            if (budget <= 0) break;
            var storage = source.handler();
            if (!storage.canExtract()) continue;
            int available = Math.min(budget, storage.extractEnergy(budget, true));
            if (available <= 0) continue;

            var targets = new ArrayList<EnergyTarget>();
            for (var port : ports) {
                var sink = port.handler();
                if (source.sameBlock(port) || !sink.canReceive()) continue;
                int capacity = sink.getMaxEnergyStored();
                int stored = sink.getEnergyStored();
                if (capacity <= 0 || stored < 0 || stored >= capacity) continue;
                int limit = energyLimit(storage, sink, available);
                if (limit > 0) limit = Math.min(limit, sink.receiveEnergy(limit, true));
                if (limit > 0) targets.add(new EnergyTarget(sink, stored, capacity, limit));
            }
            if (!targets.isEmpty()) budget -= dispatch(storage, targets, available);
        }
    }

    // Raise the least charged receivers first. Equal shares can leave working equipment stalled.
    private static int dispatch(IEnergyStorage source, List<EnergyTarget> sinks, int available) {
        long low = 0, high = ENERGY_SCALE;
        while (low < high) {
            long middle = (low + high + 1) >>> 1;
            long total = 0;
            for (var sink : sinks) {
                total += sink.demand(middle);
                if (total > available) break;
            }
            if (total <= available) low = middle;
            else high = middle - 1;
        }
        int remaining = available;
        var eligible = new ArrayList<EnergyTarget>();
        for (var sink : sinks) {
            int sent = moveEnergy(source, sink.handler(), Math.min(remaining, sink.demand(low)));
            remaining -= sent;
            if (sent < sink.limit()) eligible.add(sink);
        }
        // Give the fractional remainder to the least charged targets, respecting simulation limits.
        if (remaining > 0) {
            eligible.sort(
                    (a, b) ->
                            Long.compare(
                                    (long) a.handler().getEnergyStored() * b.capacity(),
                                    (long) b.handler().getEnergyStored() * a.capacity()));
            for (var sink : eligible) {
                if (remaining == 0) break;
                remaining -= moveEnergy(source, sink.handler(), 1);
            }
        }
        return available - remaining;
    }

    private static int moveEnergy(IEnergyStorage source, IEnergyStorage sink, int request) {
        // An earlier receiver can have changed the source's charge during this dispatch.
        request = energyLimit(source, sink, request);
        if (request <= 0) return 0;
        int available = source.extractEnergy(request, true);
        if (available <= 0) return 0;
        int accepted = sink.receiveEnergy(available, true);
        if (accepted <= 0) return 0;
        int drained = source.extractEnergy(Math.min(accepted, available), false);
        if (drained <= 0) return 0;
        int received = sink.receiveEnergy(drained, false);
        if (received < drained && source.canReceive())
            source.receiveEnergy(drained - received, false);
        return received;
    }
}
