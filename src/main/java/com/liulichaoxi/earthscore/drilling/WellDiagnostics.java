package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.research.DeepProgressData;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import java.util.*;

/** Loaded physical equipment and this well's actual state only; inspection consumes and persists nothing. */
public final class WellDiagnostics {
    private static final int MAX_ROWS=160;
    private static final class Checks {
        final ListTag rows=new ListTag();int blocked,warnings;
        void add(String code,int severity,int current,int required,Item item,BlockPos pos){add(code,severity,current,required,0,item,pos);}
        void add(String code,int severity,int current,int required,int limit,Item item,BlockPos pos){
            if(rows.size()>=MAX_ROWS)return;var row=new CompoundTag();row.putString("code",code);row.putInt("severity",severity);row.putInt("current",current);row.putInt("required",required);row.putInt("limit",limit);if(item!=null&&item!=Items.AIR)row.putString("item",BuiltInRegistries.ITEM.getKey(item).toString());if(pos!=null)row.putLong("pos",pos.asLong());rows.add(row);if(severity==2)blocked++;if(severity==1)warnings++;
        }
    }
    private static Item machine(MachineKind kind){return ModContent.MACHINES.get(kind).get().asItem();}
    private static Item bit(int tier){return switch(tier){case 1->ModContent.REINFORCED_BIT.get();case 2->ModContent.THERMAL_BIT.get();case 3->ModContent.PLASMA_BIT.get();case 4->ModContent.ELECTROMAGNETIC_PROBE.get();default->ModContent.CARBIDE_BIT.get();};}
    private static int resource(MachineBlockEntity host,MachineKind kind,boolean water){return host.nearby(kind,3).filter(MachineBlockEntity::enabled).map(m->water?m.tank.getFluidAmount():m.energy.getEnergyStored()).orElse(0);}
    public static CompoundTag snapshot(MachineBlockEntity host){
        var out=new CompoundTag();if(!(host.getLevel() instanceof ServerLevel level)||!host.kind().wellhead())return out;
        var w=host.well();var c=new Checks();var column=host.column();var at=host.getBlockPos();
        out.putUUID("well",w.id);out.putLong("pos",at.asLong());out.putString("status",w.status.name());out.putString("name",w.projectName);out.putInt("depth",(int)w.depth);out.putBoolean("active",w.active);out.putBoolean("failed",w.status.failed());out.putBoolean("canStart",!w.active&&!w.status.failed()&&!w.sealed&&w.integrity>0);out.putBoolean("canRepair",WellRepair.available(host));out.putLong("time",level.getGameTime());out.putString("blueprint",w.blueprint);out.putString("mode",w.mode.name());
        c.add("unsealed",w.sealed?2:0,w.sealed?0:1,1,null,at);
        c.add("integrity",w.integrity<=0?2:w.integrity<100?1:0,(int)w.integrity,100,ModContent.REPAIR_KIT.get(),at);
        if(w.status.failed())c.add(w.status==WellStatus.BIT_WORN?"replace_bit":"repair",2,0,1,w.status==WellStatus.BIT_WORN?bit(w.lastTechnologyTier):ModContent.REPAIR_KIT.get(),at);
        if(w.mode==WellMode.DRILL){
            if(!host.validRig()){
                var blueprint=RigBlueprints.get(w.blueprint);if(blueprint==null)c.add("blueprint",2,0,1,null,at);
                else{
                    int turns=switch(host.getBlockState().getValue(MachineBlock.FACING)){case EAST->1;case SOUTH->2;case WEST->3;default->0;};
                    for(var part:blueprint.parts()){int x=part.x(),z=part.z();for(int i=0;i<turns;i++){int old=x;x=-z;z=old;}var pos=at.offset(x,part.y(),z);boolean loaded=level.isLoaded(pos);boolean present=loaded&&BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(part.block());if(!present)c.add(loaded?"rig_part":"unloaded",2,0,1,BuiltInRegistries.BLOCK.get(part.block()).asItem(),pos);}
                    for(var need:blueprint.nearby()){int found=host.nearbyAll(need.kind(),need.radius()).size();c.add("nearby",found>=need.count()?0:2,found,need.count(),need.radius(),machine(need.kind()),null);}
                }
            }else c.add("rig_complete",0,1,1,machine(MachineKind.DRILL_CONTROLLER),at);
            var item=host.inventory.getStackInSlot(0);boolean usable=MachineBlockEntity.isBit(item)&&item.getDamageValue()<item.getMaxDamage();
            c.add("bit",usable?0:2,usable?item.getMaxDamage()-item.getDamageValue():0,1,MachineBlockEntity.isBit(item)?item.getItem():bit(w.lastTechnologyTier),at);
            if(usable){
                var tech=DrillingTechnology.of(item);boolean permitted=tech.permitted(DeepProgressData.get(level));c.add("research",permitted?0:2,permitted?1:0,1,item.getItem(),null);
                var quote=DrillingQuote.of(w,column,item);int limit=quote.ceiling();c.add("depth_limit",w.depth>=limit?1:0,(int)w.depth,limit,item.getItem(),null);
                var profile=DrillingProfile.of(w);int fee=MachineBlockEntity.powerCost(profile.basePower(tech));
                c.add("power",host.energy.getEnergyStored()>=fee?0:2,host.energy.getEnergyStored(),fee,machine(MachineKind.FUEL_GENERATOR),at);
                int mud=host.nearby(MachineKind.MUD_PUMP,3).map(m->m.tank.getFluidAmount()).orElse(0);c.add("mud",mud>=profile.mudMb()?0:2,mud,profile.mudMb(),machine(MachineKind.MUD_PUMP),null);
                var drilling=new CompoundTag();drilling.putInt("mode",profile.mode());drilling.putInt("loadPercent",w.drillLoad);drilling.putInt("headFE",fee);drilling.putInt("mudMb",profile.mudMb());drilling.putInt("ratePercent",(int)Math.round(profile.rateFactor()*100));drilling.putInt("wearPercent",(int)Math.round(profile.wearFactor()*100));drilling.putInt("bitRemaining",item.getMaxDamage()-item.getDamageValue());drilling.putInt("bitCapacity",item.getMaxDamage());drilling.putInt("pipes",quote.pipeItems());drilling.putInt("coolerFE",tech.tier()>0?MachineBlockEntity.powerCost(1000):0);drilling.putInt("coolerWater",tech.tier()>0?150:0);drilling.putInt("driveFE",tech.tier()>=3?MachineBlockEntity.powerCost(1500):0);drilling.putBoolean("editable",!w.active&&host.kind()==MachineKind.WELLHEAD);out.put("drilling",drilling);
                if(Config.DRILL_PIPE_REQUIRED.get()){
                    var supply=host.nearby(MachineKind.DRILL_CONTROLLER,3);var pipes=supply.map(m->m.inventory.getStackInSlot(0)).orElse(ItemStack.EMPTY);int count=pipes.is(ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe"))?pipes.getCount():0;
                    c.add("pipes",count>=quote.pipeItems()?0:2,count,quote.pipeItems(),ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe").get(),supply.map(MachineBlockEntity::getBlockPos).orElse(null));
                }
                boolean output=!quote.sampleDue()||host.canAcceptOutputs(com.liulichaoxi.earthscore.survey.SampleProvenance.core(column.rockAt(quote.predictedDepth()),level,at,quote.predictedDepth(),"borehole",w.id));c.add("output",output?0:2,output?1:0,1,null,at);
                if(tech.tier()==0){boolean cooling=host.nearby(MachineKind.COOLING_UNIT,3).filter(m->m.enabled()&&m.tank.getFluidAmount()>=50&&m.energy.getEnergyStored()>=MachineBlockEntity.powerCost(80)).isPresent();double temperature=cooling?15+(column.temperatureAt(w.depth)-15)*.35:column.temperatureAt(w.depth);c.add("basic_cooling",Config.ACCIDENTS.get()&&temperature>tech.bitTemperatureLimit()?2:cooling?0:1,cooling?1:0,1,machine(MachineKind.COOLING_UNIT),null);}
                if(tech.tier()>0){int water=resource(host,MachineKind.ACTIVE_COOLER,true),energy=resource(host,MachineKind.ACTIVE_COOLER,false);boolean ready=host.nearby(MachineKind.ACTIVE_COOLER,3).filter(m->m.enabled()&&m.tank.getFluidAmount()>=150&&m.energy.getEnergyStored()>=MachineBlockEntity.powerCost(1000)).isPresent();c.add("cooler",ready?0:2,ready?1:0,1,machine(MachineKind.ACTIVE_COOLER),null);c.add("cooler_water",water>=150?0:2,water,150,machine(MachineKind.ACTIVE_COOLER),null);c.add("cooler_power",energy>=MachineBlockEntity.powerCost(1000)?0:2,energy,MachineBlockEntity.powerCost(1000),machine(MachineKind.ACTIVE_COOLER),null);}
                if(tech.tier()>=3){int drive=resource(host,MachineKind.PLASMA_DRIVE,false);c.add("plasma",drive>=MachineBlockEntity.powerCost(1500)?0:2,drive,MachineBlockEntity.powerCost(1500),machine(MachineKind.PLASMA_DRIVE),null);}
                if(Config.ACCIDENTS.get()&&column.layerAt(w.depth)!=EarthLayer.CRUST){int support=resource(host,MachineKind.WELL_STABILIZER,false);c.add("stabilizer",support>=MachineBlockEntity.powerCost(1500)?0:2,support,MachineBlockEntity.powerCost(1500),machine(MachineKind.WELL_STABILIZER),null);}
                if(Config.ACCIDENTS.get()&&column.layerAt(w.depth)==EarthLayer.CRUST&&w.depth>100){int low=(int)Math.ceil(column.porePressureAt(w.depth)/(w.depth*.00981)*1000),high=(int)Math.floor(column.fracturePressureAt(w.depth)/(w.depth*.00981)*1000),weight=(int)Math.round(w.mudWeight*1000);c.add("mud_window",weight>=low&&weight<=high?0:2,weight,low,high,null,at);}
            }
        }else{
            c.add("logged",w.logged?0:2,w.logged?1:0,1,machine(MachineKind.WELL_LOGGER),at);c.add("power",host.energy.getEnergyStored()>=MachineBlockEntity.powerCost(50)?0:2,host.energy.getEnergyStored(),MachineBlockEntity.powerCost(50),machine(MachineKind.FUEL_GENERATOR),at);
            var reservoir=host.tappedReservoir();c.add("reservoir",reservoir.isPresent()?0:2,reservoir.isPresent()?1:0,1,null,at);
            if(w.mode==WellMode.PRODUCTION)c.add("production_output",host.tank.getSpace()>0?0:2,host.tank.getSpace(),1,machine(MachineKind.STORAGE_TANK),at);
            else{boolean supported=reservoir.filter(r->r.fluid()==FluidKind.HOT_WATER).isPresent();c.add("injection_target",supported?0:2,supported?1:0,1,null,at);int amount=(host.kind()==MachineKind.INJECTION_WELLHEAD?200:100)*w.injectionIntensity,water=host.tank.getFluid().getFluid()==net.minecraft.world.level.material.Fluids.WATER?host.tank.getFluidAmount():0;c.add("injection_water",water>=amount?0:host.thermalResult==com.liulichaoxi.earthscore.energy.ThermalFieldLedger.Result.WAITING?1:2,water,amount,machine(MachineKind.STORAGE_TANK),at);}
            if(reservoir.filter(host.data().thermalFields()::handles).isPresent())c.add("thermal",1,0,0,machine(MachineKind.HEAT_EXCHANGER),at);
        }
        if(Config.ACCIDENTS.get()){
            var warning=CasingSafety.warning(w,column);var grade=CasingGrade.CORE;for(var g:CasingGrade.values())if(g!=CasingGrade.LEGACY&&g.pressure()>=column.pressureAt(w.depth)&&g.temperature()>=column.temperatureAt(w.depth)){grade=g;break;}
            c.add("casing_rating",warning==null?0:2,warning==null?1:0,1,grade.item(),at);int unsupported=(int)Math.max(0,w.depth-w.casingDepth);c.add("support_length",unsupported>DrillingTechnology.of(host.inventory.getStackInSlot(0)).unsupportedLimit()?1:0,unsupported,DrillingTechnology.of(host.inventory.getStackInSlot(0)).unsupportedLimit(),ModContent.CASING.get(),at);
        }
        if(Config.ACCIDENTS.get()){boolean bop=false;for(var pos:BlockPos.betweenClosed(at.offset(-1,-1,-1),at.offset(1,1,1)))if(level.isLoaded(pos)&&level.getBlockState(pos).is(ModContent.BOP.get())){bop=true;break;}c.add("bop",bop?0:1,bop?1:0,1,ModContent.BOP.get().asItem(),at);}
        if(w.status==WellStatus.HEAT_WARNING||w.status==WellStatus.OVERHEATED)c.add("bit_heat",2,(int)w.bitTemperature,0,machine(MachineKind.COOLING_UNIT),null);
        if(w.integrity<100||w.status.failed()){var stock=host.inventory.getStackInSlot(1);boolean iron=stock.is(Items.IRON_INGOT);int count=iron?stock.getCount():stock.is(ModContent.REPAIR_KIT)?stock.getCount():0;c.add("repair_stock",w.status==WellStatus.BIT_WORN?0:WellRepair.available(host)?0:2,count,iron?4:1,iron?Items.IRON_INGOT:ModContent.REPAIR_KIT.get(),at);}
        out.put("checks",c.rows);out.putInt("blocked",c.blocked);out.putInt("warnings",c.warnings);return out;
    }
    private WellDiagnostics(){}
}
