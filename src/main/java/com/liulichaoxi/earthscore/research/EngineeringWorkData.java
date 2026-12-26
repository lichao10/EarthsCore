package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.fluids.FluidStack;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Sparse receipts after real transactions. Viewing projects cannot create or backfill work. */
public final class EngineeringWorkData extends SavedData {
    public static final int SCHEMA=1,MAX_RECORDS=4096;
    private static final long LIMIT=1_000_000_000_000L;
    private final Map<String,CompoundTag> records=new LinkedHashMap<>();
    private CompoundTag original=new CompoundTag();private boolean readOnly;
    public static EngineeringWorkData get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(EngineeringWorkData::new,EngineeringWorkData::load),"earths_core_engineering_work");}
    private static boolean actual(MachineBlockEntity m){return m.getLevel() instanceof ServerLevel l&&l.dimension().equals(Level.OVERWORLD)&&l.isLoaded(m.getBlockPos())&&l.getBlockEntity(m.getBlockPos())==m;}
    private CompoundTag row(MachineBlockEntity m,String kind,String identity){
        if(readOnly||!actual(m))return null;String key=kind+":"+m.getLevel().dimension().location()+":"+identity;var old=records.get(key);
        if(old!=null)return old;if(records.size()>=MAX_RECORDS)return null;
        var t=new CompoundTag();t.putString("recordKey",key);t.putUUID("recordId",UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)));t.putString("workKind",kind);t.putString("dimension",m.getLevel().dimension().location().toString());t.putInt("x",m.getBlockPos().getX());t.putInt("z",m.getBlockPos().getZ());t.putLong("pos",m.getBlockPos().asLong());t.putLong("firstAt",m.getLevel().getGameTime());t.putInt("generationVersion",m.data().generationVersion());t.putInt("deepCrustVersion",m.data().deepCrustVersion());records.put(key,t);return t;
    }
    private void touched(MachineBlockEntity m,CompoundTag t){t.putLong("time",m.getLevel().getGameTime());setDirty();}
    private static void add(CompoundTag t,String key,long amount){if(amount>0)t.putLong(key,Math.min(LIMIT,t.getLong(key)+Math.min(LIMIT,amount)));}
    public void drilling(MachineBlockEntity m,double before,boolean bop,int paidFE){
        if(!actual(m)||!m.kind().wellhead())return;var w=m.well();var column=m.column();
        if(w.mode!=WellMode.DRILL||!bop||w.status.failed()||w.bitTemperature>DrillingTechnology.of(m.inventory.getStackInSlot(0)).bitTemperatureLimit()||w.integrity<80||before<100||w.depth<=before||column.layerAt(before)!=EarthLayer.CRUST||column.layerAt(w.depth)!=EarthLayer.CRUST)return;
        double pressure=before*.00981*w.mudWeight;if(pressure<column.porePressureAt(before)||pressure>column.fracturePressureAt(before)||CasingSafety.warning(w,column)!=null)return;
        var t=row(m,"controlled_drilling",w.id.toString());if(t==null)return;double start=Math.max(before,t.getDouble("lastDepth"));if(w.depth<=start)return;
        t.putUUID("well",w.id);if(!t.contains("firstDepth"))t.putDouble("firstDepth",before);t.putDouble("lastDepth",w.depth);t.putInt("depth",(int)w.depth);t.putDouble("controlledMetres",Math.min(EarthProfile.RADIUS,t.getDouble("controlledMetres")+w.depth-start));add(t,"controlledCycles",1);add(t,"paidFE",paidFE);add(t,"waterMb",20);t.putDouble("lastMudWeight",w.mudWeight);t.putDouble("integrity",w.integrity);touched(m,t);
    }
    public void production(MachineBlockEntity m,Reservoir source,int volume,int paidFE){
        production(m,source,volume,paidFE,0);
    }
    public void production(MachineBlockEntity m,Reservoir source,int volume,int paidFE,int liftFE){
        if(!actual(m)||volume<=0||!m.well().logged||m.well().mode!=WellMode.PRODUCTION||source.fluid()!=FluidKind.OIL&&source.fluid()!=FluidKind.NATURAL_GAS)return;
        var t=row(m,"hydrocarbon_production",m.well().id+":"+source.id());if(t==null)return;t.putUUID("well",m.well().id);t.putString("reservoir",source.id());t.putString("fluid",source.fluid().name());t.putInt("top",source.topMetres());t.putInt("bottom",source.bottomMetres());t.putInt("depth",(int)m.well().depth);add(t,"producedMb",volume);add(t,"paidFE",paidFE);add(t,"meteredCycles",1);add(t,"liftFE",liftFE);touched(m,t);
    }
    public CompoundTag productionReceipt(UUID well,String source){return records.values().stream().filter(t->t.getString("workKind").equals("hydrocarbon_production")&&t.hasUUID("well")&&t.getUUID("well").equals(well)&&t.getString("reservoir").equals(source)).findFirst().map(CompoundTag::copy).orElseGet(CompoundTag::new);}
    public void separation(MachineBlockEntity m,int feed,FluidStack[] products,int paidFE){
        if(!actual(m)||m.kind()!=MachineKind.GAS_SEPARATOR||feed<=0||products.length!=3)return;var t=row(m,"hydrocarbon_separation",m.getBlockPos().asLong()+"");if(t==null)return;add(t,"feedMb",feed);add(t,"oilMb",products[0].getAmount());add(t,"gasMb",products[1].getAmount());add(t,"formationWaterMb",products[2].getAmount());add(t,"paidFE",paidFE);touched(m,t);
    }
    public void generation(MachineBlockEntity m,String fuel,int electrical){
        if(!actual(m)||m.kind()!=MachineKind.FUEL_GENERATOR&&m.kind()!=MachineKind.TURBINE_GENERATOR||!fuel.equals("OIL")&&!fuel.equals("NATURAL_GAS")||electrical<=0)return;
        var t=row(m,"hydrocarbon_generation",m.getBlockPos().asLong()+"");if(t==null)return;add(t,"generatedFE",electrical);add(t,fuel.equals("OIL")?"oilFE":"gasFE",electrical);touched(m,t);
    }
    public List<CompoundTag> records(ScientificData.Project p,String kind){return records.values().stream().filter(t->kind.equals(t.getString("workKind"))&&t.getString("dimension").equals(Level.OVERWORLD.location().toString())&&Math.floorDiv(t.getInt("x"),128)==Math.floorDiv(p.x,128)&&Math.floorDiv(t.getInt("z"),128)==Math.floorDiv(p.z,128)).map(CompoundTag::copy).toList();}
    public boolean readOnly(){return readOnly;}
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup){if(readOnly)return original.copy();t.merge(original.copy());t.putInt("schemaVersion",SCHEMA);var list=new ListTag();records.values().forEach(r->list.add(r.copy()));t.put("records",list);return t;}
    public static EngineeringWorkData load(CompoundTag t,HolderLookup.Provider lookup){
        var data=new EngineeringWorkData();data.original=t.copy();if(t.getInt("schemaVersion")!=SCHEMA||!t.contains("records",Tag.TAG_LIST)){data.readOnly=true;return data;}
        var list=(ListTag)t.get("records");if((!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)||list.size()>MAX_RECORDS){data.readOnly=true;return data;}
        for(var value:list){var row=(CompoundTag)value;String key=row.getString("recordKey");if(!key.isBlank()&&key.length()<=256&&row.hasUUID("recordId")&&row.getString("dimension").equals(Level.OVERWORLD.location().toString()))data.records.putIfAbsent(key,row.copy());}return data;
    }
}
