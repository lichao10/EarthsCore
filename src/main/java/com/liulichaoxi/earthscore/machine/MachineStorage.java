package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.energy.CombustionFuel;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import java.util.Set;

final class MachineStorage {
    private MachineStorage() {}

    static void save(MachineBlockEntity machine, CompoundTag tag, HolderLookup.Provider lookup) {
        tag.put("inventory", machine.inventory.serializeNBT(lookup));
        machine.ports.save(tag);
        machine.plant.save(tag, lookup);
        if (machine.kind().surveyInstrument())
            tag.put("instrumentSurvey", machine.instrumentSurvey.save());
        if (machine.kind().telemetry()) tag.put("telemetry", machine.telemetry.save());
        if (machine.kind() == MachineKind.HABITAT_CONTROLLER)
            tag.put("habitat", machine.habitat.save());
        if (machine.kind() == MachineKind.ROVER_DOCK) tag.put("rover", machine.rover.save());
        if (machine.kind() == MachineKind.DEEP_CARGO_PORT)
            tag.put("cargoPort", machine.cargo.save());
        if (machine.kind() == MachineKind.WELL_LOGGER) tag.put("wellLogger", machine.logger.save());
        if (machine.kind() == MachineKind.COMPLETION_MANIFOLD)
            tag.put("shaleManifold", machine.shale.save());
        if (machine.kind() == MachineKind.CORE_MINER) tag.put("coreMiner", machine.miner.save());
        tag.putInt("energy", machine.energy.getEnergyStored());
        tag.put("tank", machine.tank.writeToNBT(lookup, new CompoundTag()));
        tag.putInt("fuelLeft", machine.fuelLeft);
        tag.putString("fuelOrigin", machine.fuelOrigin);
        tag.putBoolean("enabled", machine.enabled);
        if (machine.fuelRemainderFE > 0) tag.putInt("fuelRemainderFE", machine.fuelRemainderFE);
        tag.putBoolean("autoSupport", machine.autoSupport);
        tag.putInt("realmTarget", machine.realmTarget);
        tag.putInt("lubricationLeft", machine.lubricationLeft);
        if (machine.process != null) machine.process.save(tag);
        if (machine.batch != null) machine.batch.save(tag);
        tag.putInt("labTemperature", machine.labTemperature);
        tag.putInt("labPressure", machine.labPressure);
        tag.putInt("archiveIndex", machine.archiveIndex);
    }

    static void load(MachineBlockEntity machine, CompoundTag tag, HolderLookup.Provider lookup) {
        machine.inventory.deserializeNBT(lookup, tag.getCompound("inventory"));
        machine.ports.load(tag);
        machine.plant.load(tag, lookup);
        if (machine.kind().surveyInstrument())
            machine.instrumentSurvey.load(tag.getCompound("instrumentSurvey"));
        if (machine.kind().telemetry()) machine.telemetry.load(tag.getCompound("telemetry"));
        if (machine.kind() == MachineKind.HABITAT_CONTROLLER)
            machine.habitat.load(tag.getCompound("habitat"));
        if (machine.kind() == MachineKind.ROVER_DOCK) machine.rover.load(tag.getCompound("rover"));
        if (machine.kind() == MachineKind.DEEP_CARGO_PORT)
            machine.cargo.load(tag.getCompound("cargoPort"));
        if (machine.kind() == MachineKind.WELL_LOGGER)
            machine.logger.load(tag.getCompound("wellLogger"));
        if (machine.kind() == MachineKind.COMPLETION_MANIFOLD)
            machine.shale.load(tag.getCompound("shaleManifold"));
        if (machine.kind() == MachineKind.CORE_MINER)
            machine.miner.load(tag.getCompound("coreMiner"));
        machine.energy.set(tag.getInt("energy"));
        machine.tank.readFromNBT(lookup, tag.getCompound("tank"));
        machine.fuelLeft = tag.getInt("fuelLeft");
        machine.fuelOrigin =
                Set.of("OIL", "NATURAL_GAS").contains(tag.getString("fuelOrigin"))
                        ? tag.getString("fuelOrigin")
                        : "";
        machine.enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        machine.fuelRemainderFE =
                Math.clamp(
                        tag.getInt("fuelRemainderFE"),
                        0,
                        CombustionFuel.output(machine.kind()) - 1);
        machine.autoSupport = tag.getBoolean("autoSupport");
        machine.realmTarget =
                tag.contains("realmTarget") ? Math.clamp(tag.getInt("realmTarget"), 0, 4) : 1;
        machine.lubricationLeft = Math.clamp(tag.getInt("lubricationLeft"), 0, 100);
        if (machine.process != null) machine.process.load(tag, machine);
        if (machine.batch != null) machine.batch.load(tag);
        machine.labTemperature =
                tag.contains("labTemperature")
                        ? Math.clamp(tag.getInt("labTemperature"), 500, 6000)
                        : 1500;
        machine.labPressure =
                tag.contains("labPressure")
                        ? Math.clamp(tag.getInt("labPressure"), 1000, 360000)
                        : 24000;
        machine.archiveIndex =
                tag.contains("archiveIndex") ? Math.max(-1, tag.getInt("archiveIndex")) : -1;
    }
}
