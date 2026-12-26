package com.liulichaoxi.earthscore.menu;

import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class EngineeringMenu extends AbstractContainerMenu {
    public final MachineBlockEntity machine;
    public final Player viewer;
    public java.util.UUID scienceSelection;
    public int scienceAction;
    public int diagnosticAction;
    public boolean diagnosticsRequested;
    public boolean productionRequested;
    public int productionAction;
    public int knownSectionSequence,knownSectionStatus,knownSectionRevision;
    private net.minecraft.nbt.CompoundTag knownSectionSnapshot=new net.minecraft.nbt.CompoundTag();
    public net.minecraft.nbt.CompoundTag knownSectionSnapshot(){return knownSectionSnapshot.copy();}
    public void knownSectionSnapshot(int sequence,int status,net.minecraft.nbt.CompoundTag snapshot){
        if(sequence!=knownSectionSequence)return;
        knownSectionStatus=status;knownSectionSnapshot=snapshot.copy();knownSectionRevision++;
    }
    private final ContainerData data;
    private final BlockPos accessPos;
    private net.minecraft.nbt.CompoundTag archiveSnapshot=new net.minecraft.nbt.CompoundTag();
    public net.minecraft.nbt.CompoundTag archiveSnapshot(){return archiveSnapshot;}
    public void archiveSnapshot(net.minecraft.nbt.CompoundTag snapshot){archiveSnapshot=snapshot.copy();}
    public EngineeringMenu(int id, Inventory inventory, RegistryFriendlyByteBuf extra) {
        this(id, inventory, (MachineBlockEntity) inventory.player.level().getBlockEntity(extra.readBlockPos()), extra.isReadable() ? extra.readBlockPos() : null);
    }
    public EngineeringMenu(int id, Inventory inventory, MachineBlockEntity machine) {
        this(id, inventory, machine, null);
    }
    public EngineeringMenu(int id, Inventory inventory, MachineBlockEntity machine, BlockPos accessPos) {
        super(ModContent.ENGINEERING_MENU.get(), id);
        if (machine == null) throw new IllegalArgumentException("Missing engineering machine");
        this.machine = machine;this.viewer=inventory.player; this.data = inventory.player.level().isClientSide ? new SimpleContainerData(machine.menuSize()) : machine.menuData();
        this.accessPos = accessPos == null ? machine.getBlockPos() : accessPos.immutable();
        addDataSlots(data);
        addSlot(new SlotItemHandler(machine.inventory, 0, 15, 131)); addSlot(new SlotItemHandler(machine.inventory, 1, 37, 131));
        for (int i = 0; i < 4; i++) addSlot(new SlotItemHandler(machine.inventory, i + 2, 228 + i * 18, 131) { @Override public boolean mayPlace(ItemStack stack) { return machine.kind()==MachineKind.ROVER_DOCK; } });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 79 + col * 18, 172 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 79 + col * 18, 230));
    }
    public int value(int index) { return data.get(index); }
    public static int joinWords(int low,int high){return(low&65535)|((high&65535)<<16);}
    public int depthMetres(){return joinWords(value(3),value(27));}
    public int casingMetres(){return joinWords(value(8),value(29));}
    public double pressureMPa(){return joinWords(value(5),value(28))/100.0;}
    public int limitMetres(){return joinWords(value(32),value(33));}
    public int deepestMetres(){return joinWords(value(35),value(36));}
    public MachineKind kind() { return machine.kind(); }
    @Override public boolean stillValid(Player player) {
        return !machine.isRemoved() && player.level().getBlockEntity(machine.getBlockPos()) == machine
                && player.level().getBlockEntity(accessPos) instanceof MachineBlockEntity access && (access==machine||access.menuTarget() == machine)
                && player.distanceToSqr(accessPos.getX() + .5, accessPos.getY() + .5, accessPos.getZ() + .5) <= 64;
    }
    @Override public boolean clickMenuButton(Player player, int id) { return stillValid(player) && machine.handleButton(player, id); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < 6) { if (!moveItemStackTo(stack, 6, slots.size(), true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 0, 2, false)&&(kind()!=MachineKind.ROVER_DOCK||!moveItemStackTo(stack,2,6,false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return original;
    }
}
