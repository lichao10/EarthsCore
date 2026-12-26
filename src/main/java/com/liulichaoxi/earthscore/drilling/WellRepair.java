package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.world.item.Items;

/** Recovery consumes real repair stock, while bit replacement keeps the physical item's actual wear. */
public final class WellRepair {
    public static boolean available(MachineBlockEntity machine){
        var w=machine.well();var bit=machine.inventory.getStackInSlot(0);var stock=machine.inventory.getStackInSlot(1);
        if(w.status==WellStatus.BIT_WORN)return MachineBlockEntity.isBit(bit)&&bit.getDamageValue()<bit.getMaxDamage();
        return (w.integrity<100||w.status.failed())&&(stock.is(ModContent.REPAIR_KIT)||stock.is(Items.IRON_INGOT)&&stock.getCount()>=4);
    }
    public static boolean apply(MachineBlockEntity machine){
        if(!available(machine))return false;
        var w=machine.well();var bit=machine.inventory.getStackInSlot(0);
        if(w.status==WellStatus.BIT_WORN){
            if(!MachineBlockEntity.isBit(bit)||bit.getDamageValue()>=bit.getMaxDamage())return false;
            w.bitWear=100.0*bit.getDamageValue()/bit.getMaxDamage();
        }else{
            if(w.integrity>=100&&!w.status.failed())return false;
            var stock=machine.inventory.getStackInSlot(1);
            if(stock.is(ModContent.REPAIR_KIT)){machine.inventory.extractItem(1,1,false);w.integrity=Math.min(100,w.integrity+60);}
            else{if(!stock.is(Items.IRON_INGOT)||stock.getCount()<4)return false;machine.inventory.extractItem(1,4,false);w.integrity=Math.min(100,w.integrity+40);}
        }
        w.active=false;w.status=WellStatus.IDLE;
        w.unsafePressureCycles=w.unsupportedCycles=w.hotCycles=w.creepCycles=w.injectionCycles=w.casingRatingCycles=0;
        return true;
    }
    private WellRepair(){}
}
