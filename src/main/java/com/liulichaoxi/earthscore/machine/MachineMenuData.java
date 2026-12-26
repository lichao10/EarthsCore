package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.drilling.Borehole;
import com.liulichaoxi.earthscore.drilling.DrillingTechnology;
import com.liulichaoxi.earthscore.energy.CombustionFuel;
import com.liulichaoxi.earthscore.energy.ProductionFluids;
import com.liulichaoxi.earthscore.energy.ThermalPlant;
import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModFluids;
import com.liulichaoxi.earthscore.research.DeepProgressData;
import com.liulichaoxi.earthscore.world.DeepRealms;

import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;

import java.util.List;

final class MachineMenuData implements ContainerData {
    private final MachineBlockEntity machine;
    private Borehole displayWell;
    private List<GeologySavedData.WellEntry> nearbyWells = List.of();
    private long wellListTick = Long.MIN_VALUE;

    private List<GeologySavedData.WellEntry> terminalWells() {
        long tick = machine.serverLevel().getGameTime();
        if (tick != wellListTick) {
            nearbyWells =
                    machine.data()
                            .nearbyWells(
                                    machine.getBlockPos().getX(), machine.getBlockPos().getZ());
            wellListTick = tick;
        }
        return nearbyWells;
    }

    MachineMenuData(MachineBlockEntity machine) {
        this.machine = machine;
    }

    private Borehole displayWell() {
        if (displayWell == null) displayWell = new Borehole();
        return displayWell;
    }

    @Override
    public int getCount() {
        return machine.menuSize();
    }

    @Override
    public void set(int index, int value) {}

    @Override
    public int get(int index) {
        if (index == ProductionBatch.RESULT)
            return machine.process == null ? 0 : machine.process.resultId;
        if (index == ProductionBatch.STEP_POWER)
            return machine.process == null ? 0 : machine.process.stepPower;
        if (index == ProductionBatch.LIMIT)
            return machine.batch == null ? 0 : machine.batch.limit();
        if (index == ProductionBatch.COMPLETED)
            return machine.batch == null ? 0 : machine.batch.completed();
        if (index >= com.liulichaoxi.earthscore.mining.CoreMinerRuntime.DATA_BEGIN)
            return machine.kind() == MachineKind.CORE_MINER ? machine.miner.menuValue(index) : 0;
        if (index >= 224 && index < 242) return machine.ports.value(index - 224);
        if (index == 243)
            return machine.kind() == MachineKind.DEEP_CARGO_PORT
                    ? machine.cargo.waterBatch()
                    : 1000;
        if (index == 242)
            return machine.kind() == MachineKind.DEEP_CARGO_PORT
                            && com.liulichaoxi.earthscore.world.DeepRealms.deep(
                                    machine.serverLevel().dimension())
                    ? machine.cargo.configuredWaterReserve()
                    : 0;
        if (index >= 198 && machine.kind() != MachineKind.COMPLETION_MANIFOLD) return 0;
        if (machine.kind().wellhead() && index >= 109 && index <= 138)
            return machine.data().thermalFields().menuValue(machine, index);
        if (machine.kind() == MachineKind.COMPLETION_MANIFOLD) {
            if (index >= com.liulichaoxi.earthscore.production.ShaleManifoldRuntime.DATA_BEGIN)
                return machine.shale.menuValue(index);
            if (index != 0 && index != 1 && index != 2 && index != 24 && (index < 91 || index > 96))
                return 0;
        }
        MachineKind kind = machine.kind();
        if (index >= 109 && index <= 121) return kind.surveyInstrument() ? surveyValue(index) : 0;
        if (index >= 122 && index <= 138 || index == 153)
            return kind.telemetry() ? telemetryValue(index) : 0;
        if (index >= 139 && index <= 151)
            return kind == MachineKind.HABITAT_CONTROLLER ? habitatValue(index) : 0;
        if (index == 152) return machine.enabled() ? 1 : 0;
        if (index >= 154 && index <= 164 && kind == MachineKind.ROVER_DOCK)
            return roverValue(index);
        if (index >= 164 && index <= 179 && kind == MachineKind.DEEP_CARGO_PORT)
            return cargoValue(index);
        if (index >= 154 && index <= 179) return 0;
        if (index >= 180 && index <= 197)
            return kind == MachineKind.WELL_LOGGER ? loggingValue(index) : 0;
        if (index >= 91 && index <= 96 && 1 + (index - 91) / 2 >= machine.plant.tankCount())
            return 0;
        Borehole w = machine.kind().wellhead() ? machine.well() : displayWell();
        var entries =
                machine.kind() == MachineKind.GEOLOGICAL_TERMINAL
                                && (index == 14
                                        || index == 15
                                        || index == 21
                                        || index >= 50 && index <= 81)
                        ? terminalWells()
                        : List.<GeologySavedData.WellEntry>of();
        var selected =
                entries.isEmpty() || machine.archiveIndex < 0
                        ? null
                        : entries.get(Math.floorMod(machine.archiveIndex, entries.size()));
        int sx = selected == null ? machine.getBlockPos().getX() : selected.x(),
                sz = selected == null ? machine.getBlockPos().getZ() : selected.z();
        var observation =
                (index == 14 || index == 15 || index >= 50 && index < 76)
                        ? machine.data().observation(sx, sz).orElse(null)
                        : null;
        if (index >= 52 && index < 76) {
            int bed = (index - 52) / 3, field = (index - 52) % 3;
            if (observation == null || bed >= observation.beds().size()) return 0;
            var b = observation.beds().get(bed);
            return field == 0 ? b.rock().ordinal() + 1 : field == 1 ? b.top() : b.bottom();
        }
        int confidence =
                index >= 12 && index <= 15 || index == 20 || index == 22
                        ? machine.data()
                                .confidence(
                                        machine.getBlockPos().getX(), machine.getBlockPos().getZ())
                        : 0;
        return switch (index) {
            case 0 -> machine.energy.getEnergyStored() / 10;
            case 1 -> machine.tank.getFluidAmount();
            case 2 -> ModFluids.kindId(machine.tank.getFluid().getFluid());
            case 3 -> (int) w.depth & 65535;
            case 4 -> (int) (w.temperature * 10);
            case 5 -> (int) (w.pressure * 100) & 65535;
            case 6 -> (int) w.integrity;
            case 7 -> (int) w.bitWear;
            case 8 -> (int) w.casingDepth & 65535;
            case 9 -> (int) (w.mudWeight * 100);
            case 10 -> w.status.ordinal();
            case 11 -> w.mode.ordinal();
            case 12 -> confidence;
            case 13 -> confidence >= 93 ? machine.column().rockAt(w.depth).ordinal() + 1 : 0;
            case 14 ->
                    observation != null
                            ? observation.low()
                            : confidence > 0
                                    ? machine.column()
                                            .reservoir()
                                            .map(r -> r.topMetres() / 100 * 100)
                                            .orElse(0)
                                    : 0;
            case 15 ->
                    observation != null
                            ? observation.high()
                            : confidence > 0
                                    ? machine.column()
                                            .reservoir()
                                            .map(r -> (r.bottomMetres() + 99) / 100 * 100)
                                            .orElse(0)
                                    : 0;
            case 16 ->
                    w.logged
                            ? machine.tappedReservoir().map(r -> r.fluid().ordinal() + 1).orElse(0)
                            : 0;
            case 17 -> machine.generatedLastCycle;
            case 18 -> machine.kind().wellhead() && machine.validRig() ? 1 : 0;
            case 19 -> machine.data().sedimentaryResearch() ? 1 : 0;
            case 20 -> confidence > 0 ? machine.column().province().type().ordinal() + 1 : 0;
            case 21 ->
                    com.liulichaoxi.earthscore.logging.KnownMohoEstimate.encoded(
                            machine.serverLevel(),
                            sx,
                            sz,
                            selected == null ? null : selected.well().id);
            case 22 -> confidence > 0 ? (int) machine.column().province().surfaceHeatFlow() : 0;
            case 23 -> machine.fuelLeft + (machine.fuelRemainderFE > 0 ? 1 : 0);
            case 24 -> machine.enabled ? 1 : 0;
            case 25 ->
                    switch (machine.kind()) {
                        case MUD_PUMP -> machine.hasWaterSource() ? 1 : 0;
                        case COOLING_UNIT ->
                                machine.tank.getFluidAmount() >= 50
                                                && machine.energy.getEnergyStored()
                                                        >= MachineBlockEntity.powerCost(80)
                                        ? 1
                                        : 0;
                        case ACTIVE_COOLER ->
                                machine.tank.getFluidAmount() >= 150
                                                && machine.energy.getEnergyStored()
                                                        >= MachineBlockEntity.powerCost(1000)
                                        ? 1
                                        : 0;
                        case WELL_STABILIZER, PLASMA_DRIVE ->
                                machine.energy.getEnergyStored()
                                                >= MachineBlockEntity.powerCost(1500)
                                        ? 1
                                        : 0;
                        case FUEL_GENERATOR, TURBINE_GENERATOR ->
                                machine.fuelLeft > 0
                                                || machine.fuelRemainderFE > 0
                                                || CombustionFuel.itemEnergy(
                                                                machine.inventory.getStackInSlot(0),
                                                                machine.kind())
                                                        > 0
                                                || !machine.tank.isEmpty()
                                        ? 1
                                        : 0;
                        case GEOTHERMAL_GENERATOR -> machine.generatedLastCycle > 0 ? 1 : 0;
                        default -> 0;
                    };
            case 26 -> (int) (w.bitTemperature * 10);
            case 27 -> (int) w.depth >>> 16;
            case 28 -> (int) (w.pressure * 100) >>> 16;
            case 29 -> (int) w.casingDepth >>> 16;
            case 30 -> machine.column().layerAt(w.depth).ordinal();
            case 31 -> DrillingTechnology.of(machine.inventory.getStackInSlot(0)).tier();
            // The tier-one operational stop depends on the actual local interface. It is
            // not a measured public rating: do not send it as a raw-Moho side channel.
            case 32 -> machine.publicDrillingLimit() & 65535;
            case 33 -> machine.publicDrillingLimit() >>> 16;
            case 34 -> DeepProgressData.get(machine.serverLevel()).mask();
            case 35 -> (int) DeepProgressData.get(machine.serverLevel()).deepest() & 65535;
            case 36 -> (int) DeepProgressData.get(machine.serverLevel()).deepest() >>> 16;
            case 37 -> machine.realmTarget;
            case 38 -> machine.getLevel().dimension().equals(Level.OVERWORLD) ? 1 : 0;
            case 39 ->
                    machine.kind() == MachineKind.LIFE_SUPPORT_STATION
                                    && machine.inventory.getStackInSlot(0).is(ModContent.EMPTY_CAN)
                            ? 1
                            : 0;
            case 40 -> machine.process == null ? 0 : machine.process.elapsed;
            case 41 -> machine.process == null ? 0 : machine.process.duration;
            case 42 -> machine.process == null ? 0 : machine.process.state.ordinal();
            case 43 -> machine.labTemperature;
            case 44 -> machine.labPressure & 65535;
            case 45 -> machine.labPressure >>> 16;
            case 46 -> w.targetDepth & 65535;
            case 47 -> w.targetDepth >>> 16;
            case 48 -> w.projectMode;
            case 49 -> w.injectionIntensity;
            case 50 -> observation == null ? 0 : observation.confidence();
            case 51 -> observation == null ? 0 : observation.receiverCount();
            case 76 -> entries.size();
            case 77 -> selected == null ? 0 : (int) selected.well().depth & 65535;
            case 78 -> selected == null ? 0 : (int) selected.well().depth >>> 16;
            case 79 -> selected == null ? 0 : selected.well().status.ordinal();
            case 80 -> selected == null ? 0 : (int) selected.well().integrity;
            case 81 -> selected == null ? 0 : machine.archiveIndex + 1;
            case 82 -> {
                int mask = 0;
                String[] nodes = {
                    "seismic_array",
                    "well_control",
                    "thermal_reservoir",
                    "high_temperature",
                    "pressure_materials",
                    "egs",
                    "integrated_geophysics",
                    "autonomous_deep_probe",
                    "core_mantle_observations",
                    "core_telemetry",
                    "habitat_maintenance"
                };
                for (int i = 0; i < nodes.length; i++)
                    if (machine.data().researched(nodes[i])) mask |= 1 << i;
                yield mask;
            }
            case 84 ->
                    machine.kind() == MachineKind.DRILL_CONTROLLER && machine.autoSupport ? 1 : 0;
            case 85 -> machine.plant.state;
            case 86 -> machine.plant.tankCount();
            case 87 -> machine.plant.heatInput;
            case 88 -> machine.plant.heatOutput;
            case 89 -> machine.plant.heatRejected;
            case 90 -> machine.plant.processed;
            case 91 -> machine.plant.tank(1).getFluidAmount();
            case 92 -> ModFluids.kindId(machine.plant.tank(1).getFluid().getFluid());
            case 93 -> machine.plant.tank(2).getFluidAmount();
            case 94 -> ModFluids.kindId(machine.plant.tank(2).getFluid().getFluid());
            case 95 -> machine.plant.tank(3).getFluidAmount();
            case 96 -> ModFluids.kindId(machine.plant.tank(3).getFluid().getFluid());
            case 97 ->
                    machine.tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.WELL_FLUID)
                            ? ProductionFluids.composition(machine.tank.getFluid()).oil()
                            : 0;
            case 98 ->
                    machine.tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.WELL_FLUID)
                            ? ProductionFluids.composition(machine.tank.getFluid()).gas()
                            : 0;
            case 99 ->
                    machine.tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.WELL_FLUID)
                            ? ProductionFluids.composition(machine.tank.getFluid()).water()
                            : 0;
            case 100 ->
                    w.logged
                                    && machine.tappedReservoir()
                                            .filter(machine.data()::artificial)
                                            .isPresent()
                            ? 1
                            : 0;
            case 101 ->
                    w.logged
                            ? machine.tappedReservoir()
                                    .filter(r -> r.fluid() == FluidKind.HOT_WATER)
                                    .map(
                                            r ->
                                                    (int)
                                                            (100.0
                                                                    * machine.data()
                                                                            .thermalRemaining(r)
                                                                    / (r.initialVolumeMb()
                                                                            * ThermalPlant
                                                                                    .HOT_HEAT_PER_MB)))
                                    .orElse(0)
                            : 0;
            case 102 ->
                    w.logged
                            ? machine.tappedReservoir()
                                    .map(r -> (int) (machine.data().connectivity(r) * 100))
                                    .orElse(0)
                            : 0;
            case 103 -> {
                var layer =
                        com.liulichaoxi.earthscore.world.DeepLayer.at(
                                machine.getLevel().dimension());
                yield layer == null ? 0 : layer.savedId() + 1;
            }
            case 104 ->
                    machine.kind() == MachineKind.DESCENT_CAPSULE
                            ? DeepRealms.boundary(machine.serverLevel(), machine.getBlockPos())
                            : 0;
            case 105 ->
                    machine.kind() == MachineKind.DESCENT_CAPSULE
                            ? (int) DeepRealms.depth(machine.serverLevel(), machine.getBlockPos())
                                    & 65535
                            : 0;
            case 106 ->
                    machine.kind() == MachineKind.DESCENT_CAPSULE
                            ? (int) DeepRealms.depth(machine.serverLevel(), machine.getBlockPos())
                                    >>> 16
                            : 0;
            case 107 ->
                    machine.kind() == MachineKind.DESCENT_CAPSULE
                            ? (int)
                                    machine.column()
                                            .temperatureAt(
                                                    DeepRealms.depth(
                                                            machine.serverLevel(),
                                                            machine.getBlockPos()))
                            : 0;
            case 108 ->
                    machine.kind() == MachineKind.DESCENT_CAPSULE
                            ? (int)
                                    (machine.column()
                                                    .pressureAt(
                                                            DeepRealms.depth(
                                                                    machine.serverLevel(),
                                                                    machine.getBlockPos()))
                                            / 100)
                            : 0;
            case 83 -> (int) w.drillPipeDepth / 1000;
            default -> 0;
        };
    }

    private int surveyValue(int index) {
        return switch (index) {
            case 109 ->
                    machine.kind().surveyInstrument()
                            ? machine.instrumentSurvey.method().ordinal() + 1
                            : 0;
            case 110 -> machine.instrumentSurvey.profile;
            case 111 -> machine.instrumentSurvey.state;
            case 112 -> machine.instrumentSurvey.elapsed;
            case 113 -> machine.instrumentSurvey.duration();
            case 114 -> machine.instrumentSurvey.sampleCount();
            case 115 ->
                    machine.instrumentSurvey.last() == null
                            ? 0
                            : machine.instrumentSurvey.last().estimate();
            case 116 ->
                    machine.instrumentSurvey.last() == null
                            ? 0
                            : machine.instrumentSurvey.last().uncertainty();
            case 117 ->
                    machine.instrumentSurvey.last() == null
                            ? 0
                            : machine.instrumentSurvey.last().confidence();
            case 118 ->
                    machine.instrumentSurvey.last() == null
                            ? 0
                            : machine.instrumentSurvey.last().minDepth();
            case 119 ->
                    machine.kind().surveyInstrument()
                            ? machine.instrumentSurvey
                                    .method()
                                    .sensitivityDepth(machine.instrumentSurvey.profile)
                            : 0;
            case 120 -> machine.instrumentSurvey.profile == 0 ? 384 : 640;
            case 121 -> machine.instrumentSurvey.interference;
            default -> 0;
        };
    }

    private int telemetryValue(int index) {
        return switch (index) {
            case 122 -> machine.telemetry.state;
            case 123 -> machine.telemetry.linkState;
            case 124 -> (int) machine.telemetry.integrity;
            case 125 ->
                    machine.telemetry.protection == null
                            ? 0
                            : machine.telemetry.protection.ordinal() + 1;
            case 126 ->
                    machine.telemetry.currentMission() == null
                            ? machine.telemetry.target & 65535
                            : machine.telemetry.currentMission().target & 65535;
            case 127 ->
                    (machine.telemetry.currentMission() == null
                                    ? machine.telemetry.target
                                    : machine.telemetry.currentMission().target)
                            >>> 16;
            case 128 ->
                    machine.telemetry.currentMission() == null
                            ? 0
                            : machine.telemetry.currentMission().state.ordinal() + 1;
            case 129 ->
                    machine.telemetry.currentMission() == null
                            ? machine.telemetry.progress
                            : machine.telemetry.currentMission().elapsed;
            case 130 ->
                    machine.telemetry.currentMission() == null
                            ? 6
                            : machine.telemetry.currentMission().duration;
            case 131 ->
                    machine.telemetry.currentMission() == null
                            ? 0
                            : machine.telemetry.currentMission().depth & 65535;
            case 132 ->
                    machine.telemetry.currentMission() == null
                            ? 0
                            : machine.telemetry.currentMission().depth >>> 16;
            case 133 -> machine.telemetry.routeLength;
            case 134 ->
                    machine.kind() == MachineKind.MISSION_CONTROL
                            ? machine.telemetry.data().received(machine.telemetry.channel).size()
                            : machine.telemetry.currentMission() == null
                                    ? machine.telemetry.observations.size()
                                    : machine.telemetry.currentMission().observations.size();
            case 135 ->
                    machine.telemetry.currentMission() == null
                            ? (int) machine.telemetry.integrity
                            : (int) machine.telemetry.currentMission().integrity;
            case 136 ->
                    machine.telemetry.currentMission() == null
                            ? 0
                            : machine.telemetry.currentMission().energyRemaining / 10;
            case 137 ->
                    machine.telemetry.currentMission() == null
                            ? 0
                            : machine.telemetry.currentMission().waterRemaining;
            case 138 -> machine.telemetry.channel == null ? 0 : 1;
            case 153 -> machine.telemetry.leaseSeconds;
            default -> 0;
        };
    }

    private int roverValue(int index) {
        return switch (index) {
            case 154 -> machine.rover.state;
            case 155 ->
                    machine.rover.current() != null
                            ? machine.rover.current().submersible() ? 2 : 1
                            : 0;
            case 156 ->
                    machine.rover.current() != null
                            ? machine.rover.current().energy.getEnergyStored() / 10
                            : 0;
            case 157 ->
                    machine.rover.current() != null
                            ? machine.rover.current().coolant.getFluidAmount()
                            : 0;
            case 158 ->
                    machine.rover.current() != null ? (int) machine.rover.current().integrity : 0;
            case 159 -> machine.rover.current() != null ? machine.rover.current().phase : 0;
            case 160 -> machine.rover.current() != null ? machine.rover.current().progress : 0;
            case 161 ->
                    machine.rover.current() != null
                            ? (int) Math.min(32767, machine.rover.current().completedTasks)
                            : 0;
            case 162 ->
                    machine.rover.current() != null
                            ? machine.rover.current().protection == null
                                    ? 0
                                    : machine.rover.current().protection.ordinal() + 1
                            : 0;
            case 163 -> machine.rover.current() != null ? machine.rover.current().task : 0;
            case 164 ->
                    machine.rover.current() != null && machine.rover.current().phaseLiner ? 1 : 0;
            default -> 0;
        };
    }

    private int cargoValue(int index) {
        return switch (index) {
            case 164 -> machine.cargo.state;
            case 165 ->
                    machine.cargo.current() != null
                            ? machine.cargo.current().phase.ordinal() + 1
                            : 0;
            case 166 -> machine.cargo.current() != null ? machine.cargo.current().progress : 0;
            case 167 ->
                    machine.cargo.current() != null
                            ? machine.cargo.current().energyRemaining / 10
                            : 0;
            case 168 ->
                    machine.cargo.current() != null ? machine.cargo.current().coolingRemaining : 0;
            case 169 -> machine.cargo.current() != null ? machine.cargo.current().waterMb : 0;
            case 170 ->
                    machine.cargo.current() != null ? machine.cargo.current().cargo.getCount() : 0;
            case 171 -> machine.cargo.destinationLayerId() + 1;
            case 172 -> machine.cargo.automatic ? 1 : 0;
            case 173 -> machine.cargo.waterCargo ? 1 : 0;
            case 174 -> Math.min(32767, machine.cargo.delivered);
            case 175 ->
                    machine.cargo.selected() != null
                            ? machine.cargo.selected().pos().getX() & 65535
                            : 0;
            case 176 ->
                    machine.cargo.selected() != null
                            ? machine.cargo.selected().pos().getX() >>> 16
                            : 0;
            case 177 ->
                    machine.cargo.selected() != null
                            ? machine.cargo.selected().pos().getZ() & 65535
                            : 0;
            case 178 ->
                    machine.cargo.selected() != null
                            ? machine.cargo.selected().pos().getZ() >>> 16
                            : 0;
            case 179 ->
                    machine.cargo.selected() != null ? machine.cargo.selected().pos().getY() : 0;
            default -> 0;
        };
    }

    private int loggingValue(int index) {
        return switch (index) {
            case 180 -> machine.logger.state();
            case 181 -> machine.logger.progress();
            case 182 -> machine.logger.totalPoints();
            case 183 -> machine.logger.targetDepth() & 65535;
            case 184 -> machine.logger.nextDepth() & 65535;
            case 185 ->
                    machine.logger.selected() != null
                            ? machine.logger.selected().drilledDepth() & 65535
                            : 0;
            case 186 ->
                    MachineBlockEntity.powerCost(
                            com.liulichaoxi.earthscore.logging.WellLogRun.START_FE);
            case 187 ->
                    MachineBlockEntity.powerCost(
                            com.liulichaoxi.earthscore.logging.WellLogRun.POINT_FE);
            case 188 ->
                    MachineBlockEntity.powerCost(
                            com.liulichaoxi.earthscore.logging.WellLogRun.PRINT_FE);
            case 189 ->
                    machine.inventory.getStackInSlot(0).getItem()
                                    instanceof com.liulichaoxi.earthscore.logging.LoggingProbeItem
                            ? Math.max(
                                    0,
                                    machine.inventory.getStackInSlot(0).getMaxDamage()
                                            - machine.inventory.getStackInSlot(0).getDamageValue())
                            : 0;
            case 190 ->
                    machine.logger.current() != null
                            ? machine.logger.current().state().ordinal() + 1
                            : 0;
            case 191 -> machine.logger.printed() ? 1 : 0;
            case 192 ->
                    machine.logger.selected() != null
                            ? machine.logger.selected().pos().getX() & 65535
                            : 0;
            case 193 ->
                    machine.logger.selected() != null
                            ? machine.logger.selected().pos().getX() >>> 16
                            : 0;
            case 194 ->
                    machine.logger.selected() != null
                            ? machine.logger.selected().pos().getZ() & 65535
                            : 0;
            case 195 ->
                    machine.logger.selected() != null
                            ? machine.logger.selected().pos().getZ() >>> 16
                            : 0;
            case 196 ->
                    machine.logger.selected() != null ? machine.logger.selected().pos().getY() : 0;
            case 197 -> machine.logger.selected() != null ? 1 : 0;
            default -> 0;
        };
    }

    private int habitatValue(int index) {
        return switch (index) {
            case 139 -> machine.habitat.state;
            case 140 -> machine.habitat.pressure;
            case 141 -> machine.habitat.oxygen;
            case 142 -> machine.habitat.volume;
            case 143 -> machine.habitat.boundaries;
            case 144 -> machine.habitat.occupants;
            case 145 -> machine.habitat.powerCost();
            case 146 -> machine.habitat.waterCost();
            case 147 -> machine.habitat.oxygenCost();
            case 148 -> machine.habitat.stableSeconds;
            case 149 -> (int) Math.min(65535, machine.habitat.poweredSeconds);
            case 150 -> (int) Math.min(65535, machine.habitat.residentSeconds);
            case 151 -> machine.habitat.warningCycles;
            default -> 0;
        };
    }
}
