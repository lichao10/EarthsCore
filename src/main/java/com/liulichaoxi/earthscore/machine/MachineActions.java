package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.drilling.Borehole;
import com.liulichaoxi.earthscore.drilling.CasingGrade;
import com.liulichaoxi.earthscore.drilling.RigBlueprints;
import com.liulichaoxi.earthscore.drilling.WellMode;
import com.liulichaoxi.earthscore.drilling.WellRepair;
import com.liulichaoxi.earthscore.drilling.WellStatus;
import com.liulichaoxi.earthscore.energy.ThermalFieldLedger;
import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.geology.RockType;
import com.liulichaoxi.earthscore.survey.SurveyEvidence;
import com.liulichaoxi.earthscore.world.DeepRealms;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

final class MachineActions {
    private MachineActions() {}

    static boolean handle(MachineBlockEntity machine, Player player, int id) {
        if (!(machine.getLevel() instanceof ServerLevel)) return false;
        if (id >= com.liulichaoxi.earthscore.logistics.AutomationPorts.ACTION_START
                && id < com.liulichaoxi.earthscore.logistics.AutomationPorts.ACTION_START + 18) {
            if (machine.kind().conduit()
                    || !(player instanceof net.minecraft.server.level.ServerPlayer)
                    || player.isSpectator()
                    || !player.isAlive()
                    || !(player.containerMenu
                            instanceof com.liulichaoxi.earthscore.menu.EngineeringMenu menu)
                    || menu.machine != machine
                    || !menu.stillValid(player)) return false;
            if (machine.kind().telemetry()
                    && machine.telemetry.channel != null
                    && !machine.telemetry
                            .data()
                            .permitted(machine.telemetry.channel, player.getUUID())) return false;
            machine.ports.cycle(
                    id - com.liulichaoxi.earthscore.logistics.AutomationPorts.ACTION_START);
            machine.setChanged();
            machine.getLevel().invalidateCapabilities(machine.getBlockPos());
            return true;
        }
        if (machine.batch != null && id == ProductionBatch.CHANGE) {
            machine.batch.cycle();
            machine.setChanged();
            return true;
        }
        if (machine.kind() == MachineKind.WELLHEAD && id == CoreSampling.ACTION) {
            return CoreSampling.take(machine, player);
        }
        if (machine.kind().wellhead() && id == 74) {
            machine.thermalResult = machine.data().thermalFields().commission(machine, player);
            machine.setChanged();
            return machine.thermalResult == ThermalFieldLedger.Result.COMMISSIONED
                    || machine.thermalResult == ThermalFieldLedger.Result.ALREADY_COMMISSIONED;
        }
        if (machine.kind() == MachineKind.CORE_MINER
                && id == com.liulichaoxi.earthscore.mining.CoreMinerRuntime.CHANGE_PROFILE) {
            machine.miner.changeProfile();
            return true;
        }
        if (machine.kind() == MachineKind.COMPLETION_MANIFOLD)
            return machine.shale.button(player, id);
        if (id == 37
                && com.liulichaoxi.earthscore.telemetry.RelayResidency.available(machine.kind()))
            return machine.telemetry.residency(player);
        if (machine.kind().surveyInstrument()) return machine.instrumentSurvey.button(player, id);
        if (machine.kind() == MachineKind.ROVER_DOCK && id >= 40 && id <= 46)
            return machine.rover.button(player, id);
        if (machine.kind() == MachineKind.DEEP_CARGO_PORT && id >= 50 && id <= 57)
            return machine.cargo.button(player, id);
        if (machine.kind() == MachineKind.WELL_LOGGER && id >= 60 && id <= 63)
            return machine.logger.button(player, id);
        if (machine.kind() == MachineKind.HABITAT_CONTROLLER) {
            if (machine.telemetry.channel != null
                    && !machine.telemetry
                            .data()
                            .permitted(machine.telemetry.channel, player.getUUID())) return false;
            if (id == 0) {
                machine.enabled = !machine.enabled;
                if (!machine.enabled) machine.telemetry.stopResidency();
                machine.setChanged();
                return true;
            }
            return machine.habitat.button(player, id);
        }
        if (machine.kind().telemetry()) {
            if (id == 0) {
                if (machine.telemetry.channel == null
                        || !machine.telemetry
                                .data()
                                .permitted(machine.telemetry.channel, player.getUUID()))
                    return false;
                machine.enabled = !machine.enabled;
                if (!machine.enabled) machine.telemetry.stopResidency();
                machine.setChanged();
                return true;
            }
            if (id == 36) return machine.telemetry.reattach(player);
            return machine.telemetry.button(player, id);
        }
        if (machine.kind() == MachineKind.DRILL_CONTROLLER && id == 20) {
            machine.autoSupport = !machine.autoSupport;
            machine.setChanged();
            return true;
        }
        if (machine.kind() == MachineKind.SURVEY_STATION && id == 0)
            return machine.arraySurvey(player);
        if (machine.kind() == MachineKind.GEOLOGICAL_TERMINAL && (id == 46 || id == 47)) {
            int n =
                    machine.data()
                            .nearbyWells(machine.getBlockPos().getX(), machine.getBlockPos().getZ())
                            .size();
            machine.archiveIndex =
                    Math.floorMod(machine.archiveIndex + 1 + (id == 46 ? -1 : 1), n + 1) - 1;
            machine.setChanged();
            return true;
        }
        if (machine.kind() == MachineKind.HPHT_PRESS && (id == 48 || id == 49)) {
            if (id == 48)
                machine.labTemperature =
                        machine.labTemperature >= 6000 ? 500 : machine.labTemperature + 500;
            else
                machine.labPressure =
                        machine.labPressure >= 360000
                                ? 1000
                                : machine.labPressure < 24000
                                        ? machine.labPressure + 1000
                                        : machine.labPressure + 12000;
            machine.setChanged();
            return true;
        }
        if (machine.kind() == MachineKind.STIMULATION_PUMP && id == 0) {
            var target =
                    machine.nearbyWells(8).stream()
                            .filter(m -> m.well().depth > 0)
                            .findFirst()
                            .orElse(null);
            if (target == null) {
                machine.plant.state = 6;
                return false;
            }
            var reservoir =
                    target.tappedReservoir()
                            .filter(
                                    r ->
                                            r.fluid() == FluidKind.HOT_WATER
                                                    && !machine.data().artificial(r));
            var managed = target.tappedReservoir().filter(machine.data().thermalFields()::handles);
            if (managed.isPresent()) {
                if (!(player instanceof net.minecraft.server.level.ServerPlayer)
                        || player.isSpectator()
                        || !player.isAlive()
                        || player.level() != machine.getLevel()
                        || player.distanceToSqr(machine.getBlockPos().getCenter()) > 64)
                    return false;
                machine.thermalResult =
                        machine.data().thermalFields().stimulate(machine, target, managed.get());
                machine.plant.state =
                        machine.thermalResult == ThermalFieldLedger.Result.STIMULATED ? 5 : 9;
                machine.setChanged();
                return machine.thermalResult == ThermalFieldLedger.Result.STIMULATED;
            }
            if (!machine.enabled
                    || machine.tank.getFluidAmount() < 1000
                    || machine.energy.getEnergyStored() < MachineBlockEntity.powerCost(2000)) {
                machine.plant.state = 1;
                return false;
            }
            if (machine.data()
                            .confidence(machine.getBlockPos().getX(), machine.getBlockPos().getZ())
                    < 42) {
                player.displayClientMessage(
                        Component.translatable("message.earths_core.stimulation_monitor"), true);
                return false;
            }
            if (reservoir.isPresent()) {
                if (!target.well().logged) return false;
                machine.data().stimulate(reservoir.get(), .1);
            } else {
                if (target.well().active) {
                    machine.plant.state = 9;
                    player.displayClientMessage(
                            Component.translatable("message.earths_core.egs_stop"), true);
                    return false;
                }
                var supply = machine.inventory.getStackInSlot(0);
                if (!supply.is(Items.GRAVEL) || supply.getCount() < 4) {
                    machine.plant.state = 10;
                    player.displayClientMessage(
                            Component.translatable("message.earths_core.egs_proppant"), true);
                    return false;
                }
                var changed =
                        machine.data()
                                .createOrStimulateArtificial(
                                        machine.serverLevel().getSeed(),
                                        target.getBlockPos().getX(),
                                        target.getBlockPos().getZ(),
                                        (int) target.well().depth,
                                        1000);
                if (changed.isEmpty()) {
                    machine.plant.state = 9;
                    player.displayClientMessage(
                            Component.translatable("message.earths_core.egs_geology"), true);
                    return false;
                }
                machine.inventory.extractItem(0, 4, false);
            }
            machine.tank.drain(1000, FluidAction.EXECUTE);
            machine.energy.consume(MachineBlockEntity.powerCost(2000));
            machine.data().research("egs");
            machine.plant.state = 5;
            machine.setChanged();
            return true;
        }
        if (machine.kind() == MachineKind.SEISMOMETER
                || machine.kind() == MachineKind.GEOPHYSICAL_SCANNER) {
            int cost =
                    MachineBlockEntity.powerCost(
                            machine.kind() == MachineKind.SEISMOMETER ? 1000 : 4000);
            if (id != 0 || machine.energy.getEnergyStored() < cost) return false;
            machine.energy.consume(cost);
            machine.data()
                    .survey(
                            machine.getBlockPos().getX(),
                            machine.getBlockPos().getZ(),
                            machine.kind() == MachineKind.SEISMOMETER ? 42 : 65,
                            machine.getLevel().getGameTime());
            machine.data()
                    .recordEvidence(
                            SurveyEvidence.seismic(
                                    machine.column(),
                                    machine.kind().id(),
                                    machine.getBlockPos(),
                                    machine.kind() == MachineKind.SEISMOMETER ? 42 : 65,
                                    machine.getLevel().getGameTime()));
            player.displayClientMessage(
                    Component.translatable("message.earths_core.survey_complete"), false);
            machine.setChanged();
            return true;
        }
        if (machine.kind() == MachineKind.DESCENT_CAPSULE) {
            if (id == 1) {
                int down = DeepRealms.adjacentTarget(machine.getLevel().dimension(), true),
                        up = DeepRealms.adjacentTarget(machine.getLevel().dimension(), false);
                int next = machine.realmTarget == down && up >= 0 ? up : down >= 0 ? down : up;
                if (next >= 0) machine.setRealmTarget(next);
                return next >= 0;
            }
            if (id == 8 || id == 9) {
                int next = DeepRealms.adjacentTarget(machine.getLevel().dimension(), id == 9);
                if (next < 0) return false;
                machine.setRealmTarget(next);
                return true;
            }
            if (id == 7 && player instanceof net.minecraft.server.level.ServerPlayer p)
                return DeepRealms.travel(p, machine.realmTarget, machine);
            return false;
        }
        if (!machine.kind().wellhead()) {
            if (id == 0) {
                machine.setEnabled(!machine.enabled());
                return true;
            }
            return false;
        }
        machine.ensureWellMode();
        Borehole w = machine.well();
        switch (id) {
            case 0 -> {
                if (w.status.failed() || w.sealed) return false;
                w.active = !w.active;
                if (!w.active) w.status = WellStatus.IDLE;
            }
            case 1 -> {
                if (machine.kind() != MachineKind.WELLHEAD) return false;
                if (!machine.tank.isEmpty() || w.status.failed()) {
                    player.displayClientMessage(
                            Component.translatable("message.earths_core.drain_before_mode"), true);
                    return false;
                }
                w.active = false;
                w.mode = WellMode.values()[(w.mode.ordinal() + 1) % WellMode.values().length];
                w.status = WellStatus.IDLE;
            }
            case 2 -> w.mudWeight = Math.min(2.2, Math.round((w.mudWeight + .1) * 10) / 10.0);
            case 3 -> w.mudWeight = Math.max(.8, Math.round((w.mudWeight - .1) * 10) / 10.0);
            case 4 -> {
                var casing = machine.inventory.getStackInSlot(1);
                var grade = CasingGrade.of(casing);
                if (grade == null) return false;
                boolean changed =
                        w.casingDepth < w.depth
                                ? w.installCasing(grade)
                                : w.upgradeCasing(grade, machine.column());
                if (!changed) return false;
                machine.inventory.extractItem(1, 1, false);
            }
            case 5 -> {
                if (!WellRepair.apply(machine)) return false;
            }
            case 6 -> {
                boolean shaleInterval =
                        w.depth >= com.liulichaoxi.earthscore.production.ShaleResource.MIN_DEPTH
                                && w.depth
                                        <= com.liulichaoxi.earthscore.production.ShaleResource
                                                .MAX_DEPTH
                                && machine.column().rockAt(w.depth) == RockType.SHALE;
                if (machine.tappedReservoir().isEmpty() && !shaleInterval
                        || machine.energy.getEnergyStored() < MachineBlockEntity.powerCost(500))
                    return false;
                machine.energy.consume(MachineBlockEntity.powerCost(500));
                w.logged = true;
                machine.data()
                        .survey(
                                machine.getBlockPos().getX(),
                                machine.getBlockPos().getZ(),
                                100,
                                machine.getLevel().getGameTime());
            }
            case 15 -> {
                int[] targets = {
                    0,
                    1000,
                    5000,
                    10000,
                    20000,
                    (int) Math.ceil(machine.column().province().mohoDepthMetres()) + 1,
                    410000,
                    660000,
                    2890000,
                    5150000,
                    6371000
                };
                int index = 0;
                for (int i = 0; i < targets.length; i++) if (targets[i] == w.targetDepth) index = i;
                w.targetDepth = targets[(index + 1) % targets.length];
            }
            case 16 -> {
                if (machine.kind() != MachineKind.WELLHEAD || w.mode != WellMode.DRILL || w.active)
                    return false;
                w.projectMode = (w.projectMode + 1) % 3;
            }
            case 17 -> {
                if (w.active) return false;
                w.sealed = !w.sealed;
                w.status = w.sealed ? WellStatus.SEALED : WellStatus.IDLE;
            }
            case 18 -> w.injectionIntensity = w.injectionIntensity % 3 + 1;
            case 19 -> {
                if (w.active) return false;
                w.blueprint = RigBlueprints.next(w.blueprint);
                var selected = RigBlueprints.get(w.blueprint);
                player.displayClientMessage(
                        Component.translatable(
                                "message.earths_core.rig_selected",
                                Component.translatable(selected.name())),
                        false);
            }
            default -> {
                return false;
            }
        }
        w.recordStatus(machine.getLevel().getGameTime());
        machine.data().setDirty();
        machine.setChanged();
        return true;
    }
}
