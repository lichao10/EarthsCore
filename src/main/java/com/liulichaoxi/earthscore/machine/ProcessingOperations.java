package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.logging.LocatedAnalysisData;
import com.liulichaoxi.earthscore.materials.PhaseExperiments;
import com.liulichaoxi.earthscore.materials.ProcessingInput;
import com.liulichaoxi.earthscore.mining.MineralExtractionData;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModProcessing;
import com.liulichaoxi.earthscore.research.ScientificData;
import com.liulichaoxi.earthscore.survey.SampleProvenance;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ProcessingOperations {
    private ProcessingOperations() {}

    static void processRecipe(MachineBlockEntity machine) {
        var input =
                new ProcessingInput(
                        machine.kind().id(),
                        machine.inventory.getStackInSlot(0),
                        machine.inventory.getStackInSlot(1));
        var found =
                machine.serverLevel()
                        .getRecipeManager()
                        .getRecipeFor(ModProcessing.TYPE.get(), input, machine.getLevel());
        if (found.isEmpty()) {
            machine.process.clear();
            return;
        }
        var recipe = found.get().value();
        var evidence =
                recipe.fieldAnalysis()
                        ? PhaseExperiments.analysis(machine, machine.inventory.getStackInSlot(0))
                        : Optional.<LocatedAnalysisData.Entry>empty();
        if (recipe.fieldAnalysis() && evidence.isEmpty()) {
            machine.process.clear();
            machine.process.state = ProcessingCycle.State.ANALYSIS;
            return;
        }
        var result =
                recipe.fieldAnalysis()
                        ? PhaseExperiments.result(
                                machine,
                                recipe,
                                evidence.orElseThrow(),
                                machine.inventory.getStackInSlot(0))
                        : recipe.result();
        String processKey = found.get().id().toString();
        if (recipe.fieldAnalysis())
            processKey +=
                    ":"
                            + evidence.orElseThrow().id()
                            + ":"
                            + machine.labTemperature
                            + ":"
                            + machine.labPressure;
        machine.process.select(processKey, recipe.time());
        if (machine.kind() == MachineKind.HPHT_PRESS
                && (machine.labTemperature < recipe.temperature()
                        || machine.labPressure < recipe.pressure())) {
            machine.process.state = ProcessingCycle.State.CONDITIONS;
            return;
        }

        List<ItemStack> remainders = new ArrayList<>();
        for (int slot = 0; slot < recipe.ingredients().size(); slot++) {
            var item = machine.inventory.getStackInSlot(slot);
            if (item.is(ModContent.OIL_CAN)
                    || item.is(ModContent.GAS_CAN)
                    || item.is(ModContent.HOT_WATER_CAN))
                remainders.add(new ItemStack(ModContent.EMPTY_CAN.get()));
            else if (item.hasCraftingRemainingItem())
                remainders.add(item.getCraftingRemainingItem());
        }
        List<ItemStack> outputs = new ArrayList<>();
        outputs.add(result);
        outputs.addAll(remainders);
        if (machine.process.advance(machine, recipe.energy(), outputs.toArray(ItemStack[]::new))) {
            if (machine.kind() == MachineKind.HPHT_PRESS)
                ScientificData.get(machine.serverLevel())
                        .experiment(
                                machine,
                                found.get().id(),
                                List.of(
                                        machine.inventory.getStackInSlot(0).copy(),
                                        machine.inventory.getStackInSlot(1).copy()));
            for (int slot = 0; slot < recipe.ingredients().size(); slot++)
                machine.inventory.extractItem(slot, 1, false);
            machine.addOutput(result.copy());
            remainders.forEach(machine::addOutput);
            machine.finishBatchCycle();
            if (machine.kind() == MachineKind.HPHT_PRESS)
                machine.data().research("pressure_materials");
        }
    }

    static void smelt(MachineBlockEntity machine) {
        var found =
                machine.serverLevel()
                        .getRecipeManager()
                        .getRecipeFor(
                                RecipeType.SMELTING,
                                new SingleRecipeInput(machine.inventory.getStackInSlot(0)),
                                machine.getLevel());
        if (found.isEmpty()) {
            machine.process.clear();
            return;
        }
        var r = found.get().value();
        var out = r.getResultItem(machine.getLevel().registryAccess());
        machine.process.select(
                found.get().id().toString(), Math.max(1, (r.getCookingTime() + 19) / 20));
        if (machine.process.advance(machine, 80, out)) {
            machine.inventory.extractItem(0, 1, false);
            machine.addOutput(out);
            machine.finishBatchCycle();
        }
    }

    static void analyzeCore(MachineBlockEntity machine) {
        var stack = machine.inventory.getStackInSlot(0);
        if (stack.isEmpty()) {
            machine.process.clear();
            return;
        }
        for (var entry : ModContent.CORES.entrySet()) {
            if (!stack.is(entry.getValue())) continue;
            var rock = entry.getKey();
            var data = stack.get(DataComponents.CUSTOM_DATA);
            machine.process.select(
                    "analysis:" + rock.id() + ":" + (data == null ? 0 : data.hashCode()), 4);
            var level = machine.serverLevel();
            var report = SampleProvenance.report(stack, rock, level, machine.getBlockPos());
            if (machine.process.elapsed == 3) MineralExtractionData.describeTarget(level, report);
            if (!machine.process.advance(machine, 200, report)) return;

            machine.inventory.extractItem(0, 1, false);
            machine.addOutput(report);
            machine.finishBatchCycle();
            machine.data().discoverCore(rock);
            machine.data().research("analyzed_" + rock.id());
            SampleProvenance.origin(report)
                    .ifPresent(
                            origin -> {
                                var source =
                                        level.getServer()
                                                .getLevel(
                                                        ResourceKey.create(
                                                                Registries.DIMENSION,
                                                                origin.dimension()));
                                if (source != null)
                                    GeologySavedData.get(source).recordAnalysis(origin);
                            });
            ScientificData.get(level).analysis(level, report);
            return;
        }
        machine.process.clear();
    }
}
