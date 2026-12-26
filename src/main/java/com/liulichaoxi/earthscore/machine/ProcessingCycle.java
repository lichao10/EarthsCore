package com.liulichaoxi.earthscore.machine;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** A paid second belongs to one recipe and, for experiments, one sample and set of conditions. */
final class ProcessingCycle {
    enum State {
        IDLE,
        POWER,
        OUTPUT,
        RUNNING,
        CONDITIONS,
        ANALYSIS
    }

    private String recipe = "";
    int elapsed;
    int duration;
    int stepPower;
    int resultId;
    State state = State.IDLE;

    void select(String key, int seconds) {
        if (!recipe.equals(key)) elapsed = 0;
        recipe = key;
        duration = seconds;
        stepPower = resultId = 0;
        state = State.IDLE;
    }

    void clear() {
        select("", 0);
    }

    boolean advance(MachineBlockEntity machine, int basePower, ItemStack... results) {
        stepPower = MachineBlockEntity.powerCost(basePower);
        resultId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(results[0].getItem());
        if (!machine.enabled()) return false;
        if (!machine.canAcceptOutputs(results)) {
            state = State.OUTPUT;
            return false;
        }
        if (machine.energy.getEnergyStored() < stepPower) {
            state = State.POWER;
            return false;
        }
        machine.energy.consume(stepPower);
        machine.recordGeneration(1);
        state = State.RUNNING;
        if (++elapsed < duration) return false;
        elapsed = 0;
        return true;
    }

    void save(CompoundTag tag) {
        tag.putInt("processingTicks", elapsed);
        tag.putInt("processingTotal", duration);
        tag.putString("processingRecipe", recipe);
    }

    void load(CompoundTag tag, MachineBlockEntity machine) {
        elapsed = Math.clamp(tag.getInt("processingTicks"), 0, 3600);
        duration = Math.clamp(tag.getInt("processingTotal"), 0, 3600);
        recipe = tag.getString("processingRecipe");
        if (machine.kind() == MachineKind.CORE_ANALYZER
                && recipe.startsWith("analysis:")
                && recipe.indexOf(':', 9) < 0
                && !machine.inventory.getStackInSlot(0).has(DataComponents.CUSTOM_DATA)) {
            recipe += ":0";
        }
    }
}
