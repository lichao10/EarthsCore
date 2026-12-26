package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.drilling.Borehole;
import com.liulichaoxi.earthscore.drilling.CasingGrade;
import com.liulichaoxi.earthscore.drilling.CasingSafety;
import com.liulichaoxi.earthscore.drilling.DrillSimulation;
import com.liulichaoxi.earthscore.drilling.DrillingProfile;
import com.liulichaoxi.earthscore.drilling.DrillingQuote;
import com.liulichaoxi.earthscore.drilling.DrillingTechnology;
import com.liulichaoxi.earthscore.drilling.WellMode;
import com.liulichaoxi.earthscore.drilling.WellStatus;
import com.liulichaoxi.earthscore.energy.ProductionFluids;
import com.liulichaoxi.earthscore.energy.ThermalPlant;
import com.liulichaoxi.earthscore.geology.EarthProfile;
import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.geology.Reservoir;
import com.liulichaoxi.earthscore.geology.RockType;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModFluids;
import com.liulichaoxi.earthscore.research.DeepProgressData;
import com.liulichaoxi.earthscore.research.Discovery;
import com.liulichaoxi.earthscore.research.ScientificData;
import com.liulichaoxi.earthscore.survey.SampleProvenance;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.Optional;

final class WellOperations {
    private WellOperations() {}

    static void operateWell(MachineBlockEntity machine) {
        Borehole w = machine.well();
        if (w.mode != WellMode.DRILL) {
            w.temperature = machine.column().temperatureAt(w.depth);
            w.pressure = machine.column().pressureAt(w.depth);
            if (w.logged)
                machine.tappedReservoir()
                        .filter(machine.data().thermalFields()::handles)
                        .flatMap(r -> machine.data().thermalFields().snapshot(r.id()))
                        .ifPresent(s -> w.temperature = s.temperatureDeciC() / 10.0);
        }
        if (w.sealed) {
            w.active = false;
            w.status = WellStatus.SEALED;
            return;
        }
        var automationController =
                machine.nearby(MachineKind.DRILL_CONTROLLER, 3)
                        .filter(MachineBlockEntity::automaticSupport);
        if (w.status == WellStatus.BIT_WORN
                && automationController.isPresent()
                && MachineBlockEntity.isBit(machine.inventory.getStackInSlot(0))
                && machine.inventory.getStackInSlot(0).getDamageValue()
                        < machine.inventory.getStackInSlot(0).getMaxDamage()) {
            w.bitWear =
                    100.0
                            * machine.inventory.getStackInSlot(0).getDamageValue()
                            / machine.inventory.getStackInSlot(0).getMaxDamage();
            w.status = WellStatus.IDLE;
            w.active = true;
        }
        if (!w.active || w.status.failed()) return;
        if (w.integrity <= 0) {
            DrillSimulation.fail(w, WellStatus.COLLAPSE, 0);
            machine.data().setDirty();
            return;
        }
        if (w.mode != WellMode.DRILL) {
            if (CasingSafety.check(w, machine.column(), Config.ACCIDENTS.get()))
                produceOrInject(machine);
            return;
        }
        if (w.targetDepth > 0 && w.depth >= w.targetDepth) {
            w.active = false;
            w.status =
                    w.depth >= EarthProfile.RADIUS
                            ? WellStatus.EARTH_CENTER
                            : WellStatus.TARGET_REACHED;
            machine.data().setDirty();
            return;
        }
        if (!machine.validRig()) {
            w.status = WellStatus.STRUCTURE_REQUIRED;
            return;
        }
        ItemStack bit = machine.inventory.getStackInSlot(0);
        if (!MachineBlockEntity.isBit(bit)) {
            w.status = WellStatus.BIT_REQUIRED;
            return;
        }
        if (bit.getMaxDamage() <= 0 || bit.getDamageValue() >= bit.getMaxDamage()) {
            w.bitWear = 100;
            DrillSimulation.fail(w, WellStatus.BIT_WORN, 0);
            machine.data().setDirty();
            return;
        }
        DrillingTechnology tech = DrillingTechnology.of(bit);
        DeepProgressData progress = DeepProgressData.get(machine.serverLevel());
        w.lastTechnologyTier = tech.tier();
        // Older worlds already contain legitimate drilling results but no deep-progress file yet.
        progress.recordDepth(machine.column(), w.depth);
        if (!tech.permitted(progress)) {
            w.status = WellStatus.RESEARCH_REQUIRED;
            return;
        }
        var profile = DrillingProfile.of(w);
        int drillPower = MachineBlockEntity.powerCost(profile.basePower(tech));
        if (machine.energy.getEnergyStored() < drillPower) {
            w.status = WellStatus.POWER_REQUIRED;
            return;
        }
        Optional<MachineBlockEntity> pump =
                machine.nearby(MachineKind.MUD_PUMP, 3)
                        .filter(m -> m.tank.getFluidAmount() >= profile.mudMb());
        if (pump.isEmpty()) {
            w.status = WellStatus.MUD_REQUIRED;
            return;
        }
        var quote = DrillingQuote.of(w, machine.column(), bit);
        int ceiling = quote.ceiling();
        double prediction = quote.predictedDepth();
        boolean reservoirContact = quote.reservoirContact(), sampleDue = quote.sampleDue();
        if (sampleDue
                && !machine.canAcceptOutputs(
                        SampleProvenance.core(
                                machine.column().rockAt(prediction),
                                machine.serverLevel(),
                                machine.getBlockPos(),
                                prediction,
                                "borehole",
                                w.id))) {
            w.status = WellStatus.OUTPUT_FULL;
            return;
        }
        // Preflight every required auxiliary before installing casing/pipes or spending any
        // FE/water.
        Optional<MachineBlockEntity> activeCooler = Optional.empty(),
                plasmaDrive = Optional.empty();
        if (tech.tier() > 0) {
            activeCooler =
                    machine.nearby(MachineKind.ACTIVE_COOLER, 3)
                            .filter(
                                    m ->
                                            m.enabled
                                                    && m.tank.getFluidAmount() >= 150
                                                    && m.energy.getEnergyStored()
                                                            >= MachineBlockEntity.powerCost(1000));
            if (activeCooler.isEmpty()) {
                w.status = WellStatus.ACTIVE_COOLING_REQUIRED;
                return;
            }
            if (tech.tier() >= 3) {
                plasmaDrive =
                        machine.nearby(MachineKind.PLASMA_DRIVE, 3)
                                .filter(
                                        m ->
                                                m.enabled
                                                        && m.energy.getEnergyStored()
                                                                >= MachineBlockEntity.powerCost(
                                                                        1500));
                if (plasmaDrive.isEmpty()) {
                    w.status = WellStatus.PLASMA_REQUIRED;
                    return;
                }
            }
        }
        if (Config.DRILL_PIPE_REQUIRED.get() && quote.pipeItems() > 0) {
            var pipes =
                    machine.nearby(MachineKind.DRILL_CONTROLLER, 3)
                            .orElseThrow()
                            .inventory
                            .getStackInSlot(0);
            if (!pipes.is(ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe"))
                    || pipes.getCount() < quote.pipeItems()) {
                w.status = WellStatus.PIPE_REQUIRED;
                return;
            }
        }
        if (automationController.isPresent() && w.depth < tech.depthLimit(machine.column())) {
            var grade = CasingGrade.of(machine.inventory.getStackInSlot(1));
            while (grade != null
                    && !machine.inventory.getStackInSlot(1).isEmpty()
                    && w.depth - w.casingDepth >= tech.unsupportedLimit() * .45
                    && w.installCasing(grade)) machine.inventory.extractItem(1, 1, false);
            while (grade != null
                    && !machine.inventory.getStackInSlot(1).isEmpty()
                    && CasingSafety.warning(w, machine.column()) != null) {
                w.active = false;
                boolean upgraded = w.upgradeCasing(grade, machine.column());
                w.active = true;
                if (!upgraded) break;
                machine.inventory.extractItem(1, 1, false);
            }
        }
        if (Config.DRILL_PIPE_REQUIRED.get() && prediction > w.drillPipeDepth) {
            var supply = machine.nearby(MachineKind.DRILL_CONTROLLER, 3).orElseThrow();
            var pipes = supply.inventory.getStackInSlot(0);
            if (!pipes.is(ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe"))) {
                w.status = WellStatus.PIPE_REQUIRED;
                return;
            }
            int length = quote.pipeLength(), required = quote.pipeItems();
            if (pipes.getCount() < required) {
                w.status = WellStatus.PIPE_REQUIRED;
                return;
            }
            supply.inventory.extractItem(0, required, false);
            w.drillPipeDepth = Math.min(EarthProfile.RADIUS, w.drillPipeDepth + required * length);
            machine.data().setDirty();
        }
        boolean stabilized = false;
        double coolingFraction = .35;
        if (tech.tier() > 0) {
            plasmaDrive.ifPresent(m -> m.energy.consume(MachineBlockEntity.powerCost(1500)));
            activeCooler.orElseThrow().tank.drain(150, FluidAction.EXECUTE);
            activeCooler.orElseThrow().energy.consume(MachineBlockEntity.powerCost(1000));
            coolingFraction = .045;
            var stabilizer =
                    machine.nearby(MachineKind.WELL_STABILIZER, 3)
                            .filter(
                                    m ->
                                            m.enabled
                                                    && m.energy.getEnergyStored()
                                                            >= MachineBlockEntity.powerCost(1500));
            if (stabilizer.isPresent()) {
                stabilizer.get().energy.consume(MachineBlockEntity.powerCost(1500));
                stabilized = true;
            }
        }
        boolean cooled =
                machine.nearby(MachineKind.COOLING_UNIT, 3)
                        .filter(
                                m ->
                                        m.enabled
                                                && m.tank.getFluidAmount() >= 50
                                                && m.energy.getEnergyStored()
                                                        >= MachineBlockEntity.powerCost(80))
                        .map(
                                m -> {
                                    m.tank.drain(50, FluidAction.EXECUTE);
                                    m.energy.consume(MachineBlockEntity.powerCost(80));
                                    m.coolingWorkUntil = machine.getLevel().getGameTime() + 25;
                                    machine.getLevel()
                                            .setBlock(
                                                    m.getBlockPos(),
                                                    m.getBlockState()
                                                            .setValue(MachineBlock.ACTIVE, true),
                                                    Block.UPDATE_CLIENTS);
                                    return true;
                                })
                        .orElse(false);
        cooled = cooled || tech.tier() > 0;
        boolean bop = machine.hasBlockNearby(ModContent.BOP.get(), 1);
        double oldDepth = w.depth;
        w.bitWear = 100.0 * bit.getDamageValue() / bit.getMaxDamage();
        machine.energy.consume(drillPower);
        pump.get().tank.drain(profile.mudMb(), FluidAction.EXECUTE);
        boolean advanced =
                DrillSimulation.step(
                        w,
                        machine.column(),
                        new DrillSimulation.Controls(
                                quote.speed(),
                                ceiling,
                                cooled,
                                bop,
                                Config.ACCIDENTS.get(),
                                bit.is(ModContent.CARBIDE_BIT) ? 1.6 : 1,
                                tech.tier(),
                                coolingFraction,
                                stabilized,
                                tech.unsupportedLimit(),
                                tech.bitTemperatureLimit()));
        if (advanced) {
            com.liulichaoxi.earthscore.research.EngineeringWorkData.get(machine.serverLevel())
                    .drilling(machine, oldDepth, bop, drillPower);
            int damage =
                    profile.bitDamage(
                            machine.column().rockAt(oldDepth).hardness(), w.depth - oldDepth, tech);
            var controller = machine.nearby(MachineKind.DRILL_CONTROLLER, 3).orElseThrow();
            if (machine.lubricationLeft <= 0
                    && controller
                            .inventory
                            .getStackInSlot(1)
                            .is(ModContent.INDUSTRIAL_MATERIALS.get("lubricant_can"))) {
                controller.inventory.extractItem(1, 1, false);
                machine.lubricationLeft = 100;
            }
            if (machine.lubricationLeft > 0) {
                damage = Math.max(1, (int) Math.ceil(damage * .65));
                machine.lubricationLeft--;
            }
            bit.setDamageValue(Math.min(bit.getMaxDamage(), bit.getDamageValue() + damage));
            if (bit.getDamageValue() >= bit.getMaxDamage()) {
                machine.inventory.setStackInSlot(0, ItemStack.EMPTY);
                DrillSimulation.fail(w, WellStatus.BIT_WORN, 0);
            }
            if (reservoirContact && w.depth == prediction
                    || oldDepth == 0
                    || (int) (oldDepth / tech.sampleInterval())
                            != (int) (w.depth / tech.sampleInterval())
                    || machine.column().rockAt(oldDepth) != machine.column().rockAt(w.depth)) {
                RockType sampled = machine.column().rockAt(w.depth);
                machine.addOutput(
                        SampleProvenance.core(
                                sampled,
                                machine.serverLevel(),
                                machine.getBlockPos(),
                                w.depth,
                                "borehole",
                                w.id));
                machine.data().discoverCore(sampled);
            }
            machine.data()
                    .survey(
                            machine.getBlockPos().getX(),
                            machine.getBlockPos().getZ(),
                            93,
                            machine.getLevel().getGameTime());
            if (w.temperature >= 1000) machine.data().research("high_temperature");
            if (w.depth > 100 && bop) machine.data().research("well_control");
            for (Discovery discovery : progress.recordDepth(machine.column(), w.depth)) {
                for (var player :
                        machine.serverLevel()
                                .getPlayers(
                                        p ->
                                                p.blockPosition().distSqr(machine.getBlockPos())
                                                        < 4096))
                    player.displayClientMessage(
                            Component.translatable(
                                    "message.earths_core.discovery",
                                    Component.translatable(discovery.key())),
                            false);
            }
        }
        machine.data().setDirty();
    }

    private static void produceOrInject(MachineBlockEntity machine) {
        Borehole w = machine.well();
        Optional<Reservoir> target = machine.tappedReservoir();
        if (target.isEmpty()) {
            w.status = WellStatus.DRY_WELL;
            w.active = false;
            return;
        }
        if (!w.logged) {
            w.status = WellStatus.RESERVOIR_FOUND;
            w.active = false;
            return;
        }
        if (w.mode == WellMode.PRODUCTION
                && com.liulichaoxi.earthscore.production.ProductionOperation.hydrocarbon(
                        target.get())) {
            com.liulichaoxi.earthscore.production.ProductionOperation.run(machine, target.get());
            return;
        }
        if (machine.energy.getEnergyStored() < MachineBlockEntity.powerCost(50)) {
            w.status = WellStatus.POWER_REQUIRED;
            return;
        }
        Reservoir r = target.get();
        if (r.fluid() == FluidKind.HOT_WATER && machine.data().thermalFields().handles(r)) {
            if (w.mode == WellMode.INJECTION
                    && Config.INDUCED_SEISMICITY.get()
                    && w.injectionIntensity == 3) {
                w.status = WellStatus.INJECTION_WARNING;
                if (++w.injectionCycles >= 3)
                    DrillSimulation.fail(w, WellStatus.INDUCED_SEISMICITY, 25);
                machine.data().setDirty();
                return;
            }
            w.injectionCycles = 0;
            int before = machine.tank.getFluidAmount();
            machine.thermalResult =
                    w.mode == WellMode.INJECTION
                            ? machine.data().thermalFields().inject(machine, r)
                            : machine.data()
                                    .thermalFields()
                                    .produce(machine, r, machine.tank.getSpace());
            switch (machine.thermalResult) {
                case PRODUCING -> {
                    w.status = WellStatus.PRODUCING;
                    ScientificData.get(machine.serverLevel())
                            .production(machine, machine.tank.getFluidAmount() - before);
                }
                case INJECTING -> w.status = WellStatus.INJECTING;
                case POWER_REQUIRED -> w.status = WellStatus.POWER_REQUIRED;
                case OUTPUT_FULL -> w.status = WellStatus.OUTPUT_FULL;
                case WATER_REQUIRED ->
                        w.status =
                                w.mode == WellMode.INJECTION
                                        ? WellStatus.INJECTION_WATER_REQUIRED
                                        : WellStatus.THERMAL_CIRCULATION_REQUIRED;
                case HEAT_DEPLETED -> {
                    w.status = WellStatus.HEAT_DEPLETED;
                    w.active = false;
                }
                case UNSAFE -> w.status = WellStatus.CASING_WARNING;
                case WAITING -> w.status = WellStatus.THERMAL_WAITING;
                default -> w.status = WellStatus.THERMAL_CIRCULATION_REQUIRED;
            }
            machine.data().setDirty();
            machine.setChanged();
            return;
        }
        if (w.mode == WellMode.INJECTION) {
            if (r.fluid() != FluidKind.HOT_WATER) {
                w.status = WellStatus.INJECTION_UNSUPPORTED;
                return;
            }
            int amount =
                    (machine.kind() == MachineKind.INJECTION_WELLHEAD ? 200 : 100)
                            * w.injectionIntensity;
            if (machine.tank.getFluid().getFluid() != Fluids.WATER
                    || machine.tank.getFluidAmount() < amount) {
                w.status = WellStatus.INJECTION_WATER_REQUIRED;
                return;
            }
            if (Config.INDUCED_SEISMICITY.get() && w.injectionIntensity == 3) {
                w.status = WellStatus.INJECTION_WARNING;
                if (++w.injectionCycles >= 3) {
                    DrillSimulation.fail(w, WellStatus.INDUCED_SEISMICITY, 25);
                    machine.data().setDirty();
                }
                return;
            }
            w.injectionCycles = 0;
            machine.tank.drain(amount, FluidAction.EXECUTE);
            machine.data().reinject(r, amount);
            machine.energy.consume(MachineBlockEntity.powerCost(50));
            w.status = WellStatus.INJECTING;
            if (machine.kind() == MachineKind.INJECTION_WELLHEAD) {
                int loss = (int) Math.ceil(amount * (machine.data().artificial(r) ? .05 : .10));
                int supplied = Math.min(loss, machine.plant.tank(1).getFluidAmount());
                int accepted = machine.data().replenishThermalWater(r, supplied);
                machine.plant.tank(1).drain(accepted, FluidAction.EXECUTE);
            }
        } else {
            double fraction =
                    Config.INFINITE_RESERVOIRS.get()
                            ? 1
                            : (double) machine.data().remaining(r) / r.initialVolumeMb();
            if (machine.data().artificial(r)) fraction = 1;
            boolean thermal = r.fluid() == FluidKind.HOT_WATER;
            if (thermal && !Config.INFINITE_RESERVOIRS.get())
                fraction =
                        Math.min(
                                fraction,
                                (double) machine.data().thermalRemaining(r)
                                        / (r.initialVolumeMb() * ThermalPlant.HOT_HEAT_PER_MB));
            var booster =
                    machine.nearby(MachineKind.PUMPJACK, 3)
                            .filter(
                                    m ->
                                            m.enabled
                                                    && m.energy.getEnergyStored()
                                                            >= MachineBlockEntity.powerCost(120));
            boolean boosted = booster.isPresent();
            int request =
                    Math.min(
                            machine.tank.getSpace(),
                            (int) ((50 + 200 * fraction) * (boosted ? 1.6 : 1)));
            if (request <= 0) {
                w.status = WellStatus.OUTPUT_FULL;
                return;
            }
            boolean mixture =
                    machine.kind() == MachineKind.PRODUCTION_WELLHEAD
                            && (r.fluid() == FluidKind.OIL || r.fluid() == FluidKind.NATURAL_GAS);
            FluidStack fluid =
                    mixture
                            ? ProductionFluids.mixture(r, fraction, request)
                            : new FluidStack(ModFluids.fluid(r.fluid()), request);
            if (mixture
                    && !machine.tank.isEmpty()
                    && machine.tank.getFluid().getFluid() == ModFluids.fluid(FluidKind.WELL_FLUID))
                fluid = machine.tank.getFluid().copyWithAmount(request);
            int accepted = machine.tank.fill(fluid, FluidAction.SIMULATE);
            if (accepted <= 0) {
                w.status = WellStatus.OUTPUT_FULL;
                return;
            }
            int volume =
                    thermal
                            ? machine.data()
                                    .extractThermal(r, accepted, Config.INFINITE_RESERVOIRS.get())
                            : machine.data().extract(r, accepted, Config.INFINITE_RESERVOIRS.get());
            if (volume <= 0) {
                if (thermal && machine.data().thermalRemaining(r) > 0) {
                    w.status = WellStatus.THERMAL_CIRCULATION_REQUIRED;
                    return;
                }
                w.status = thermal ? WellStatus.HEAT_DEPLETED : WellStatus.DEPLETED;
                w.active = false;
                return;
            }
            fluid.setAmount(volume);
            machine.tank.fill(fluid, FluidAction.EXECUTE);
            machine.energy.consume(MachineBlockEntity.powerCost(50));
            if (!thermal)
                com.liulichaoxi.earthscore.research.EngineeringWorkData.get(machine.serverLevel())
                        .production(machine, r, volume, MachineBlockEntity.powerCost(50));
            if (thermal) ScientificData.get(machine.serverLevel()).production(machine, volume);
            booster.ifPresent(
                    m -> {
                        m.energy.consume(MachineBlockEntity.powerCost(120));
                        m.generatedLastCycle = 1;
                        m.setChanged();
                    });
            w.status = WellStatus.PRODUCING;
        }
        machine.data().setDirty();
    }
}
