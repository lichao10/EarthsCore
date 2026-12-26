package com.liulichaoxi.earthscore.mining;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.logging.LocatedAnalysisData;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** An analyzed borehole core selects a finite local ore lens, without excavating terrain blocks. */
public final class CoreMinerRuntime {
    public static final int DATA_BEGIN = 244;
    public static final int CHANGE_PROFILE = 75;

    public enum Field {
        STATUS,
        PROGRESS,
        REMAINING,
        CAPACITY,
        PRODUCT,
        DEPTH_LOW,
        DEPTH_HIGH,
        ROCK,
        PROFILE,
        NEXT_PROFILE,
        STEP_FE;

        public int index() {
            return DATA_BEGIN + ordinal();
        }
    }

    public enum Profile {
        STANDARD(8, 400, 25),
        ECONOMY(12, 200, 15);
        public final int seconds, power, water;

        Profile(int seconds, int power, int water) {
            this.seconds = seconds;
            this.power = power;
            this.water = water;
        }

        public static Profile fromId(int id) {
            return id == 1 ? ECONOMY : STANDARD;
        }
    }

    private Profile profile = Profile.STANDARD;
    private Profile nextProfile = Profile.STANDARD;

    public void changeProfile() {
        nextProfile = nextProfile == Profile.STANDARD ? Profile.ECONOMY : Profile.STANDARD;
        if (progress == 0) profile = nextProfile;
        host.setChanged();
    }

    public enum Status {
        REPORT,
        WELL,
        STOP_WELL,
        ROCK,
        BIT,
        POWER,
        WATER,
        OUTPUT,
        EXHAUSTED,
        PAUSED,
        MINING
    }

    private final MachineBlockEntity host;
    private Status status = Status.REPORT;
    private String activeVein = "";
    private int progress, remaining, capacity, itemId, depth, rock;

    public CoreMinerRuntime(MachineBlockEntity host) {
        this.host = host;
    }

    public int progress() {
        return progress;
    }

    public Status status() {
        return status;
    }

    public void tick() {
        remaining = capacity = itemId = depth = rock = 0;
        var report = host.inventory.getStackInSlot(0);
        if (!report.is(ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get())
                || !report.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .contains("earths_core_analysis", Tag.TAG_COMPOUND)) {
            status = Status.REPORT;
            return;
        }
        var found =
                LocatedAnalysisData.get(host.serverLevel())
                        .forSample(report)
                        .filter(LocatedAnalysisData.Entry::supported);
        if (found.isEmpty() || !found.get().source().equals("borehole")) {
            status = Status.REPORT;
            return;
        }
        var source = found.get();
        depth = source.depth();
        rock = source.rock().ordinal() + 1;
        var geology = host.data();
        if (!host.serverLevel().dimension().equals(Level.OVERWORLD)
                || !source.dimension().equals(host.serverLevel().dimension().location())
                || source.generationVersion() != geology.generationVersion()
                || source.deepCrustVersion() != geology.deepCrustVersion()) {
            status = Status.WELL;
            return;
        }
        MachineBlockEntity wellhead = originalWell(source);
        if (wellhead == null || Math.round(wellhead.well().depth) < depth || depth < 250) {
            status = Status.WELL;
            return;
        }
        var well = wellhead.well();
        if (well.active || well.sealed || well.integrity <= 0 || well.status.failed()) {
            status = Status.STOP_WELL;
            return;
        }
        var column = wellhead.column();
        var selected =
                MineralExtractionData.vein(
                        host.serverLevel(), source.x(), source.z(), source.rock());
        if (depth >= column.province().mohoDepthMetres() || selected.isEmpty()) {
            status = Status.ROCK;
            return;
        }
        var vein = selected.get();
        var ledger = MineralExtractionData.get(host.serverLevel());
        remaining = ledger.remaining(vein);
        capacity = vein.capacity();
        itemId = BuiltInRegistries.ITEM.getId(vein.product().getItem());
        if (!activeVein.equals(vein.id())) {
            progress = 0;
            profile = nextProfile;
            activeVein = vein.id();
        }
        if (remaining == 0) {
            status = Status.EXHAUSTED;
            return;
        }
        if (!host.enabled()) {
            status = Status.PAUSED;
            return;
        }
        var bit = host.inventory.getStackInSlot(1);
        if (!MachineBlockEntity.isBit(bit) || bit.getDamageValue() >= bit.getMaxDamage()) {
            status = Status.BIT;
            return;
        }
        if (!host.canAcceptOutputs(vein.product())) {
            status = Status.OUTPUT;
            return;
        }
        int cost = MachineBlockEntity.powerCost(profile.power);
        if (host.energy.getEnergyStored() < cost) {
            status = Status.POWER;
            return;
        }
        if (host.tank.getFluid().getFluid() != Fluids.WATER
                || host.tank.getFluidAmount() < profile.water) {
            status = Status.WATER;
            return;
        }
        host.energy.consume(cost);
        host.tank.drain(profile.water, FluidAction.EXECUTE);
        host.recordGeneration(1);
        status = Status.MINING;
        if (++progress >= profile.seconds) {
            progress = 0;
            profile = nextProfile;
            if (ledger.extract(vein)) {
                host.addOutput(vein.product());
                remaining--;
                host.finishBatchCycle();
                if (!host.enabled()) status = Status.PAUSED;
                bit.setDamageValue(bit.getDamageValue() + 1);
                if (bit.getDamageValue() >= bit.getMaxDamage())
                    host.inventory.setStackInSlot(1, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
    }

    private MachineBlockEntity originalWell(LocatedAnalysisData.Entry source) {
        var pos = host.getBlockPos();
        if (Math.abs(source.x() - pos.getX()) > 3 || Math.abs(source.z() - pos.getZ()) > 3)
            return null;
        var level = host.serverLevel();
        var at =
                new net.minecraft.core.BlockPos.MutableBlockPos(source.x(), pos.getY(), source.z());
        if (!level.isLoaded(at)) return null;
        // Match the closest wellhead first when players stack equipment in the same column.
        for (int dy : WELL_HEIGHTS) {
            at.setY(pos.getY() + dy);
            if (level.getBlockEntity(at) instanceof MachineBlockEntity candidate
                    && candidate.kind() == MachineKind.WELLHEAD
                    && candidate.well().id.equals(source.well())) return candidate;
        }
        return null;
    }

    private static final int[] WELL_HEIGHTS = {0, -1, 1, -2, 2};
    private static final Field[] FIELDS = Field.values();

    public int menuValue(int index) {
        return switch (FIELDS[index - DATA_BEGIN]) {
            case STATUS -> status.ordinal();
            case PROGRESS -> progress;
            case REMAINING -> remaining;
            case CAPACITY -> capacity;
            case PRODUCT -> itemId;
            case DEPTH_LOW -> depth & 65535;
            case DEPTH_HIGH -> depth >>> 16;
            case ROCK -> rock;
            case PROFILE -> profile.ordinal();
            case NEXT_PROFILE -> nextProfile.ordinal();
            case STEP_FE -> MachineBlockEntity.powerCost(profile.power);
        };
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("vein", activeVein);
        tag.putInt("progress", progress);
        tag.putBoolean("economy", profile == Profile.ECONOMY);
        tag.putBoolean("nextEconomy", nextProfile == Profile.ECONOMY);
        return tag;
    }

    public void load(CompoundTag tag) {
        activeVein = tag.getString("vein");
        profile = tag.getBoolean("economy") ? Profile.ECONOMY : Profile.STANDARD;
        nextProfile =
                tag.contains("nextEconomy")
                        ? Profile.fromId(tag.getBoolean("nextEconomy") ? 1 : 0)
                        : profile;
        progress = Math.clamp(tag.getInt("progress"), 0, profile.seconds - 1);
    }
}
