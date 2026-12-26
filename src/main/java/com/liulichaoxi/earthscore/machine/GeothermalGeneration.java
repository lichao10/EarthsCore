package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.drilling.WellMode;
import com.liulichaoxi.earthscore.energy.ThermalFluids;
import com.liulichaoxi.earthscore.energy.ThermalPlant;
import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.geology.Reservoir;
import com.liulichaoxi.earthscore.registry.ModFluids;

import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.List;
import java.util.Optional;

final class GeothermalGeneration {
    private GeothermalGeneration() {}

    static void generateGeothermal(MachineBlockEntity machine) {
        if (!machine.enabled
                || machine.energy.getEnergyStored() > MachineBlockEntity.ENERGY_CAPACITY - 1000)
            return;
        List<MachineBlockEntity> wells = machine.nearbyWells(8);
        for (MachineBlockEntity production : wells) {
            if (production.well().mode != WellMode.PRODUCTION
                    || !production.well().logged
                    || production.tank.getFluidAmount() < 100
                    || production.tank.getFluid().getFluid()
                            != ModFluids.fluid(FluidKind.HOT_WATER)) continue;
            Optional<Reservoir> r = production.tappedReservoir();
            if (r.isEmpty()) continue;
            for (MachineBlockEntity injection : wells) {
                if (injection == production
                        || !injection.well().active
                        || injection.well().mode != WellMode.INJECTION
                        || !injection.well().logged
                        || injection
                                .tappedReservoir()
                                .filter(v -> v.id().equals(r.get().id()))
                                .isEmpty()) continue;
                if (injection.tank.fill(new FluidStack(Fluids.WATER, 100), FluidAction.SIMULATE)
                        != 100) continue;
                int fe =
                        Math.clamp(
                                (int)
                                        (production.column().temperatureAt(production.well().depth)
                                                * 5),
                                300,
                                1000);
                fe += (int) (600 * machine.data().connectivity(r.get()));
                var density = ThermalFluids.heatPerMb(production.tank.getFluid());
                if (density.isEmpty()) continue;
                if (ThermalFluids.source(production.tank.getFluid())
                        .filter(source -> !source.equals(r.get().id()))
                        .isPresent()) continue;
                fe = fe * density.getAsInt() / (int) ThermalPlant.HOT_HEAT_PER_MB;
                if (machine.energy.getEnergyStored() > MachineBlockEntity.ENERGY_CAPACITY - fe)
                    return;
                production.tank.drain(100, FluidAction.EXECUTE);
                injection.tank.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE);
                machine.energy.add(fe);
                machine.generatedLastCycle = fe;
                machine.data().research("thermal_reservoir");
                return;
            }
        }
    }
}
