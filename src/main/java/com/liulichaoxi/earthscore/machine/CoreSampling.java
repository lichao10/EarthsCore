package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.drilling.DrillingTechnology;
import com.liulichaoxi.earthscore.drilling.WellMode;
import com.liulichaoxi.earthscore.research.DeepProgressData;
import com.liulichaoxi.earthscore.survey.SampleProvenance;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** A short sidewall sample at the current, already drilled crustal depth. */
public final class CoreSampling {
    public static final int ACTION = 77;
    public static final int POWER = 1200;
    public static final int WATER = 100;

    private CoreSampling() {}

    static boolean take(MachineBlockEntity head, Player player) {
        var well = head.well();
        var level = head.serverLevel();
        if (player.isSpectator() || !player.isAlive()) return false;
        if (well.active
                || well.sealed
                || well.mode != WellMode.DRILL
                || well.status.failed()
                || well.integrity <= 0) return explain(player, "stop");
        if (!level.dimension().equals(Level.OVERWORLD)
                || well.depth < 250
                || Math.round(well.depth) >= head.column().province().mohoDepthMetres())
            return explain(player, "depth");
        if (!head.validRig()) return explain(player, "rig");
        var bit = head.inventory.getStackInSlot(0);
        var tech = DrillingTechnology.of(bit);
        if (!MachineBlockEntity.isBit(bit)
                || bit.getDamageValue() >= bit.getMaxDamage()
                || well.depth > tech.depthLimit(head.column())
                || !tech.permitted(DeepProgressData.get(level))) return explain(player, "bit");
        var pump = head.nearby(MachineKind.MUD_PUMP, 3).orElse(null);
        if (pump == null
                || pump.tank.getFluid().getFluid() != Fluids.WATER
                || pump.tank.getFluidAmount() < WATER) return explain(player, "water", WATER);
        int cost = MachineBlockEntity.powerCost(POWER);
        if (head.energy.getEnergyStored() < cost) return explain(player, "power", cost);
        var rock = head.column().rockAt(well.depth);
        var core =
                SampleProvenance.core(
                        rock, level, head.getBlockPos(), well.depth, "borehole", well.id);
        if (!head.canAcceptOutputs(core)) return explain(player, "full");

        head.energy.consume(cost);
        pump.tank.drain(WATER, FluidAction.EXECUTE);
        bit.setDamageValue(bit.getDamageValue() + 1);
        well.bitWear = 100.0 * bit.getDamageValue() / bit.getMaxDamage();
        if (bit.getDamageValue() >= bit.getMaxDamage())
            head.inventory.setStackInSlot(0, ItemStack.EMPTY);
        head.addOutput(core);
        head.data().discoverCore(rock);
        head.data().setDirty();
        player.displayClientMessage(
                Component.translatable(
                        "message.earths_core.sample_taken",
                        Math.round(well.depth),
                        Component.translatable(rock.translationKey())),
                true);
        return true;
    }

    private static boolean explain(Player player, String key, Object... args) {
        player.displayClientMessage(
                Component.translatable("message.earths_core.sample_" + key, args), true);
        return false;
    }
}
