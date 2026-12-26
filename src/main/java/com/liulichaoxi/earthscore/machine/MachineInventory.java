package com.liulichaoxi.earthscore.machine;

import static com.liulichaoxi.earthscore.machine.MachineBlockEntity.isBit;
import static com.liulichaoxi.earthscore.machine.MachineBlockEntity.isCasing;

import com.liulichaoxi.earthscore.energy.CombustionFuel;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModProcessing;
import com.liulichaoxi.earthscore.research.ScientificProjects;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

final class MachineInventory extends ItemStackHandler {
    private final MachineBlockEntity owner;

    MachineInventory(MachineBlockEntity owner) {
        super(6);
        this.owner = owner;
    }

    @Override
    protected void onContentsChanged(int slot) {
        owner.setChanged();
    }

    private boolean acceptsIngredient(int slot, ItemStack stack) {
        var level = owner.getLevel();
        if (level == null) return true;
        var other = getStackInSlot(1 - slot);
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModProcessing.TYPE.get())) {
            var recipe = holder.value();
            if (!recipe.machine().equals(owner.kind().id())) continue;
            var inputs = recipe.ingredients();
            if (slot >= inputs.size() || !inputs.get(slot).test(stack)) continue;
            if (other.isEmpty() || inputs.size() == 2 && inputs.get(1 - slot).test(other))
                return true;
        }
        return false;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (owner.kind() == MachineKind.COMPLETION_MANIFOLD)
            return owner.shale.acceptsItem(slot, stack);
        if (owner.kind() == MachineKind.CORE_MINER)
            return slot == 0
                    ? stack.is(ModContent.INDUSTRIAL_MATERIALS.get("geological_report"))
                    : slot == 1 && isBit(stack);
        if (owner.kind() == MachineKind.PRESSURE_FEEDTHROUGH) return true;
        if (slot >= 2) return owner.kind() == MachineKind.ROVER_DOCK;
        if (owner.kind() == MachineKind.WELL_LOGGER)
            return slot == 0
                    ? stack.getItem() instanceof com.liulichaoxi.earthscore.logging.LoggingProbeItem
                    : stack.is(Items.PAPER);
        if (ScientificProjects.workbench(owner.kind())) {
            if (slot == 0
                    && (stack.is(Items.PAPER)
                            || stack.is(
                                    ModContent.INDUSTRIAL_MATERIALS
                                            .get("geological_report")
                                            .get()))) return true;
            if (slot == 1
                    && (stack.is(ModContent.PROJECT_DOSSIER.get())
                            || stack.is(ModContent.TELEMETRY_LINKER.get()))) return true;
        }
        if (owner.kind() == MachineKind.FUEL_GENERATOR
                || owner.kind() == MachineKind.TURBINE_GENERATOR)
            return slot == 0 && CombustionFuel.itemEnergy(stack, owner.kind()) > 0;
        if (owner.kind().wellhead())
            return slot == 0
                    ? isBit(stack)
                    : isCasing(stack)
                            || stack.is(Items.IRON_INGOT)
                            || stack.is(ModContent.REPAIR_KIT);
        if (owner.kind() == MachineKind.DRILL_CONTROLLER)
            return slot == 0
                    ? stack.is(ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe"))
                    : stack.is(ModContent.INDUSTRIAL_MATERIALS.get("lubricant_can"));
        if (owner.kind().processing()) return acceptsIngredient(slot, stack);
        if (owner.kind() == MachineKind.ELECTRIC_FURNACE) {
            var level = owner.getLevel();
            return slot == 0
                    && (level == null
                            || level.getRecipeManager()
                                    .getRecipeFor(
                                            RecipeType.SMELTING,
                                            new SingleRecipeInput(stack),
                                            level)
                                    .isPresent());
        }
        if (owner.kind() == MachineKind.CORE_ANALYZER)
            return slot == 0 && ModContent.CORES.values().stream().anyMatch(i -> stack.is(i));
        if (owner.kind() == MachineKind.GAS_SEPARATOR)
            return slot == 0 && stack.is(ModContent.EMPTY_CAN);
        if (owner.kind() == MachineKind.LIFE_SUPPORT_STATION)
            return slot == 0 && stack.is(ModContent.EMPTY_CAN);
        if (owner.kind() == MachineKind.STIMULATION_PUMP)
            return slot == 0 && stack.is(Items.GRAVEL);
        if (owner.kind() == MachineKind.HABITAT_CONTROLLER)
            return slot == 0
                    ? stack.is(ModContent.DEEP_MATERIALS.get("oxygen_cell"))
                            || stack.is(ModContent.REPAIR_KIT)
                    : isCasing(stack);
        if (owner.kind() == MachineKind.ROVER_DOCK)
            return slot == 0
                    ? stack.is(ModContent.PRESSURE_ROVER)
                            || stack.is(ModContent.CORE_SUBMERSIBLE)
                            || stack.is(ModContent.EMPTY_CAN)
                            || stack.is(ModContent.CARBIDE_BIT)
                            || stack.is(ModContent.REPAIR_KIT)
                            || stack.is(ModContent.PHASE_INSULATION_LINER)
                    : stack.is(ModContent.ROVER_ROUTE_CARD) || isCasing(stack);
        if (owner.kind() == MachineKind.DEEP_CARGO_PORT) return slot == 0 || isCasing(stack);
        if (owner.kind().telemetry())
            return slot == 0
                    ? stack.is(ModContent.REPAIR_KIT)
                            || owner.kind() == MachineKind.PROBE_LAUNCHER
                                    && stack.is(ModContent.ELECTROMAGNETIC_PROBE)
                    : isCasing(stack);
        return slot == 0 && stack.is(Items.PAPER);
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot == 1 && owner.kind() == MachineKind.COMPLETION_MANIFOLD
                        || slot == 0
                                && (owner.kind().wellhead()
                                        || owner.kind() == MachineKind.WELL_LOGGER)
                ? 1
                : 64;
    }

    /** Pipes can insert only into input slots and extract only output slots. */
    final IItemHandler automation =
            new IItemHandler() {
                public int getSlots() {
                    return MachineInventory.this.getSlots();
                }

                public ItemStack getStackInSlot(int slot) {
                    return MachineInventory.this.getStackInSlot(slot);
                }

                public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    return slot < 2
                                    || owner.kind() == MachineKind.PRESSURE_FEEDTHROUGH
                                    || owner.kind() == MachineKind.ROVER_DOCK
                            ? MachineInventory.this.insertItem(slot, stack, simulate)
                            : stack;
                }

                public ItemStack extractItem(int slot, int amount, boolean simulate) {
                    return slot >= 2 || owner.kind() == MachineKind.PRESSURE_FEEDTHROUGH
                            ? MachineInventory.this.extractItem(slot, amount, simulate)
                            : ItemStack.EMPTY;
                }

                public int getSlotLimit(int slot) {
                    return MachineInventory.this.getSlotLimit(slot);
                }

                public boolean isItemValid(int slot, ItemStack stack) {
                    return MachineInventory.this.isItemValid(slot, stack);
                }
            };

    boolean canFit(ItemStack... outputs) {
        var slots = new ItemStack[4];
        for (int i = 0; i < slots.length; i++) slots[i] = getStackInSlot(i + 2);
        for (var output : outputs) if (!place(slots, output)) return false;
        return true;
    }

    void insertOutput(ItemStack output) {
        if (output.isEmpty()) return;
        var slots = new ItemStack[4];
        for (int i = 0; i < slots.length; i++) slots[i] = getStackInSlot(i + 2);
        if (!place(slots, output)) return;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != getStackInSlot(i + 2)) setStackInSlot(i + 2, slots[i]);
        }
    }

    // Project into a shallow copy so a full byproduct slot never consumes the primary result.
    private static boolean place(ItemStack[] slots, ItemStack output) {
        int left = output.getCount();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < slots.length && left > 0; i++) {
                var current = slots[i];
                if (current.isEmpty() != (pass == 1)) continue;
                if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, output))
                    continue;
                int moved =
                        Math.min(left, Math.min(64, output.getMaxStackSize()) - current.getCount());
                if (moved <= 0) continue;
                slots[i] = output.copyWithCount(current.getCount() + moved);
                left -= moved;
            }
        }
        return left == 0;
    }
}
