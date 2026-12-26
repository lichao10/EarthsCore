package com.liulichaoxi.earthscore.geology;
import com.liulichaoxi.earthscore.drilling.Borehole;
import com.liulichaoxi.earthscore.survey.SurveyRecord;
import com.liulichaoxi.earthscore.survey.SurveyObservation;
import com.liulichaoxi.earthscore.survey.SurveyEvidence;
import com.liulichaoxi.earthscore.survey.SurveyMethod;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import com.liulichaoxi.earthscore.energy.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;
/** Only player changes are saved. Raw geology remains generated from the dimension's world seed. */
public final class GeologySavedData extends SavedData {
    private final int generationVersion;
    private final int deepCrustVersion;
    public GeologySavedData(){this(2);}
    public GeologySavedData(int version){this(version,DeepCrustProfile.LEGACY_VERSION);}
    public GeologySavedData(int version,int deepCrustVersion){
        generationVersion=Math.clamp(version,1,2);
        this.deepCrustVersion=DeepCrustProfile.requireVersion(deepCrustVersion);
        if(generationVersion!=2&&deepCrustVersion!=DeepCrustProfile.LEGACY_VERSION)throw new IllegalArgumentException("Regional deep crust requires geology V2");
        setDirty();
    }
    public int generationVersion(){return generationVersion;}
    public int deepCrustVersion(){return deepCrustVersion;}
    public GeologicalColumn column(long seed,int x,int z){return GeologyGenerator.generate(seed,x,z,generationVersion,deepCrustVersion);}
    private final Map<Long, Borehole> wells = new HashMap<>();
    private final Map<Long, SurveyRecord> surveys = new HashMap<>();
    private final Map<String, Long> depletion = new HashMap<>();
    private final Set<RockType> cores = EnumSet.noneOf(RockType.class);
    private final Map<Long,SurveyObservation> observations=new HashMap<>();
    private final Set<String> research=new HashSet<>();
    private final SurveyEvidenceLedger measurements = new SurveyEvidenceLedger();
    private final Map<String,Double> connectivity=new HashMap<>();
    private final Map<String,ArtificialThermalReservoir> artificialThermal=new LinkedHashMap<>();
    private final Map<String,Long> thermalHeatUsed=new HashMap<>();
    private final ThermalFieldLedger thermalFields=new ThermalFieldLedger(this);
    private CompoundTag original=new CompoundTag();
    private Tag opaqueThermalFields;
    public ThermalFieldLedger thermalFields(){return thermalFields;}
    public Optional<Reservoir> artificialAt(int x,int z,double depth){return artificialThermal.values().stream().filter(r->r.contains(x,z,depth)).map(r->r.reservoir).findFirst();}
    public boolean artificial(Reservoir r){return artificialThermal.containsKey(r.id());}
    public Optional<Reservoir> createOrStimulateArtificial(long seed,int x,int z,int depth,int suppliedWater){
        var column=column(seed,x,z);
        if(suppliedWater<=0||suppliedWater>ArtificialThermalReservoir.WATER_CAPACITY||depth<2500||depth>Math.min(12000,column.province().mohoDepthMetres()-1)||column.temperatureAt(depth)<140||column.fault().activity()>.65||column.reservoir().filter(r->r.contains(depth)).isPresent())return Optional.empty();
        var rock=column.rockAt(depth);if(rock!=RockType.GRANITE&&rock!=RockType.BASALT&&rock!=RockType.GNEISS&&rock!=RockType.SCHIST&&rock!=RockType.GABBRO&&rock!=RockType.GRANULITE)return Optional.empty();
        var existing=artificialAt(x,z,depth);ArtificialThermalReservoir pocket;
        if(existing.isPresent()){if(thermalFields.handles(existing.get()))return Optional.empty();pocket=artificialThermal.get(existing.get().id());}else{if(thermalFields.readOnly()||artificialThermal.size()>=4096)return Optional.empty();String id="egs:v"+generationVersion+":"+x+":"+z+":"+Math.floorDiv(depth,500);pocket=new ArtificialThermalReservoir(id,x,z,depth);artificialThermal.put(id,pocket);}
        if(suppliedWater<=0||pocket.waterStock+suppliedWater>ArtificialThermalReservoir.WATER_CAPACITY)return Optional.empty();
        pocket.waterStock+=suppliedWater;pocket.connectivity=Math.min(1,pocket.connectivity+.1);setDirty();return Optional.of(pocket.reservoir);
    }
    public long thermalBudget(Reservoir r){var pocket=artificialThermal.get(r.id());return pocket==null?Math.max(0,r.initialVolumeMb()*ThermalPlant.HOT_HEAT_PER_MB-thermalHeatUsed.getOrDefault(r.id(),depletion.getOrDefault(r.id(),0L)*ThermalPlant.HOT_HEAT_PER_MB)):pocket.heatRemaining();}
    public long thermalRemaining(Reservoir r){return thermalFields.handles(r)&&!thermalFields.validBudget(r)?0:thermalBudget(r);}
    public int extractThermal(Reservoir r,int request,boolean infinite){
        if(thermalFields.handles(r))return 0; // Managed sources cannot silently fall back to legacy full-density extraction.
        int amount=(int)Math.min(Math.max(0,request),infinite?Integer.MAX_VALUE:thermalRemaining(r)/ThermalPlant.HOT_HEAT_PER_MB);
        long before=thermalHeatUsed.getOrDefault(r.id(),depletion.getOrDefault(r.id(),0L)*ThermalPlant.HOT_HEAT_PER_MB);int taken=extract(r,amount,infinite);
        if(!infinite&&taken>0){var pocket=artificialThermal.get(r.id());if(pocket==null)thermalHeatUsed.put(r.id(),before+taken*ThermalPlant.HOT_HEAT_PER_MB);else pocket.heatUsed+=taken*ThermalPlant.HOT_HEAT_PER_MB;setDirty();}return taken;
    }
    /** Low-level same-thread adapter. The owner ledger commits its matching revision before any other world callback. */
    public boolean withdrawMeasuredThermal(Reservoir r,int water,int density){
        long heat=(long)water*density;
        if(r.fluid()!=FluidKind.HOT_WATER||water<=0||density<1||density>18||!thermalFields.validBudget(r)||remaining(r)<water||thermalBudget(r)<heat)return false;
        var pocket=artificialThermal.get(r.id());long before=thermalBudget(r);if(pocket==null){depletion.merge(r.id(),(long)water,Long::sum);thermalHeatUsed.put(r.id(),r.initialVolumeMb()*18-before+heat);}
        else{pocket.waterStock-=water;pocket.heatUsed+=heat;}setDirty();return true;
    }
    public void restoreMeasuredThermalWater(Reservoir r,int supplied,int accepted){
        if(supplied<0||accepted<0||accepted>supplied||!thermalFields.validBudget(r)||accepted>r.initialVolumeMb()-remaining(r))throw new IllegalStateException("Invalid preflighted managed water return");
        var pocket=artificialThermal.get(r.id());if(pocket==null){if(accepted>0)depletion.compute(r.id(),(id,used)->Math.max(0,(used==null?0:used)-accepted));}else{pocket.waterStock+=accepted;pocket.waterLost+=supplied-accepted;}setDirty();
    }
    public Optional<SurveyObservation> observation(int x,int z){return Optional.ofNullable(observations.get(surveyKey(x,z)));}
    public List<SurveyEvidence> evidence(int x,int z){return measurements.evidence(x,z);}
    public void recordEvidence(SurveyEvidence value){
        if (measurements.recordEvidence(value)) {
            evaluateEvidence(value.cellX()*128+64, value.cellZ()*128+64);
            setDirty();
        }
    }
    public int evidenceMask(int x,int z){return measurements.evidenceMask(x,z);}
    public Set<RockType> analyzedCell(int x,int z){return measurements.analyzedCell(x,z);}
    public Set<RockType> analyzedWell(UUID id){return measurements.analyzedWell(id);}
    public void recordAnalysis(SampleProvenance.Origin origin){
        measurements.recordAnalysis(origin);
        evaluateEvidence(origin.x(),origin.z());
        setDirty();
    }
    private void evaluateEvidence(int x,int z){if(evidenceMask(x,z)==15&&!analyzedCell(x,z).isEmpty())research("integrated_geophysics");}
    public void observe(int x,int z,SurveyObservation observation){long key=surveyKey(x,z);if(observations.get(key)==null||observations.get(key).confidence()<=observation.confidence()){observations.put(key,observation);survey(x,z,observation.confidence(),observation.time());setDirty();}}
    public void research(String node){if(research.add(node))setDirty();}
    public boolean researched(String node){return research.contains(node);}
    public double connectivity(Reservoir r){if(thermalFields.handles(r))return thermalFields.snapshot(r.id()).map(s->s.connectivityPpm()/1_000_000.0).orElse(0.0);var pocket=artificialThermal.get(r.id());return pocket==null?connectivity.getOrDefault(r.id(),.25):pocket.connectivity;}
    public void stimulate(Reservoir r,double amount){if(thermalFields.handles(r))return;connectivity.put(r.id(),Math.clamp(connectivity(r)+amount,.25,1));setDirty();}
    public record WellEntry(int x,int z,Borehole well){}
    public List<WellEntry> nearbyWells(int x,int z){return wells.entrySet().stream().map(e->{var p=BlockPos.of(e.getKey());return new WellEntry(p.getX(),p.getZ(),e.getValue());}).filter(e->e.well.depth>0).sorted(Comparator.comparingDouble(e->(double)(e.x-x)*(e.x-x)+(double)(e.z-z)*(e.z-z))).limit(64).toList();}
    public static GeologySavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(()->newWorldData(level),GeologySavedData::load),"earths_core_geology_v1");
    }
    private static GeologySavedData newWorldData(ServerLevel level){
        if(!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)&&level.getServer().overworld()!=null){var main=get(level.getServer().overworld());return new GeologySavedData(main.generationVersion,main.deepCrustVersion);}
        // An initialized pre-existing world without a geology file must also retain the legacy algorithm.
        boolean initialized=!(level.getLevelData() instanceof net.minecraft.world.level.storage.ServerLevelData data)||data.isInitialized();
        return newWorld(initialized,com.liulichaoxi.earthscore.Config.NEW_WORLD_GENERATION.get(),com.liulichaoxi.earthscore.Config.NEW_WORLD_DEEP_CRUST.get());
    }
    /** Pure selection shared with the real SavedData factory; existing files bypass it entirely. */
    public static GeologySavedData newWorld(boolean initialized,int configuredGeneration,int configuredDeepCrust){
        if(initialized)return new GeologySavedData(1,DeepCrustProfile.LEGACY_VERSION);
        return new GeologySavedData(configuredGeneration,configuredGeneration==1?DeepCrustProfile.LEGACY_VERSION:configuredDeepCrust);
    }
    public static long siteKey(int x, int z) { return BlockPos.asLong(x, 0, z); }
    public static long surveyKey(int x, int z) { return siteKey(Math.floorDiv(x, 128), Math.floorDiv(z, 128)); }
    public Borehole well(int x, int z) {
        return wells.computeIfAbsent(siteKey(x, z), key -> { setDirty(); return new Borehole(); });
    }
    public Optional<Borehole> existingWell(int x, int z) { return Optional.ofNullable(wells.get(siteKey(x, z))); }
    public int confidence(int x, int z) { return surveys.getOrDefault(surveyKey(x, z), new SurveyRecord(0, 0)).confidence(); }
    /** Known cells only. Reading a database tile never generates or reveals new geology. */
    public CompoundTag evidenceCell(int cellX,int cellZ){
        long key=siteKey(cellX,cellZ);var t=new CompoundTag();t.putInt("x",cellX);t.putInt("z",cellZ);var s=surveys.get(key);
        if(s!=null){t.putInt("confidence",s.confidence());t.putLong("time",s.surveyedAt());}
        var observation=observations.get(key);if(observation!=null)t.put("observation",observation.save());
        ListTag readings=new ListTag();for(var value:evidence(cellX*128+64,cellZ*128+64))readings.add(value.save());if(!readings.isEmpty())t.put("surveyEvidence",readings);
        ListTag analyzed=new ListTag();for(var rock:analyzedCell(cellX*128+64,cellZ*128+64))analyzed.add(StringTag.valueOf(rock.name()));if(!analyzed.isEmpty())t.put("analyzedRocks",analyzed);
        t.putInt("evidenceMask",evidenceMask(cellX*128+64,cellZ*128+64));
        return t;
    }
    public void survey(int x, int z, int confidence, long time) {
        long key = surveyKey(x, z); int previous = confidence(x, z);
        surveys.put(key, new SurveyRecord(Math.max(previous, confidence), time)); setDirty();
    }
    public long remaining(Reservoir r) { var pocket=artificialThermal.get(r.id());return pocket==null?Math.max(0, r.initialVolumeMb() - depletion.getOrDefault(r.id(), 0L)):pocket.waterStock; }
    public int extract(Reservoir r, int request, boolean infinite) {
        if (request <= 0) return 0;
        int taken = (int) Math.min(request, infinite ? Long.MAX_VALUE : remaining(r));
        if (!infinite && taken > 0) { var pocket=artificialThermal.get(r.id());if(pocket==null)depletion.merge(r.id(), (long) taken, Long::sum);else pocket.waterStock-=taken;setDirty(); }
        return taken;
    }
    public void reinject(Reservoir r, int amount) {
        if(thermalFields.handles(r))return;
        var pocket=artificialThermal.get(r.id());if(pocket!=null){if(amount>0){long recovered=amount*95L/100,accepted=Math.min(recovered,ArtificialThermalReservoir.WATER_CAPACITY-pocket.waterStock);pocket.waterStock+=accepted;pocket.waterLost+=amount-accepted;setDirty();}return;}
        // Reinjection recovers water, but cooling gradually reduces the usable thermal reserve.
        if (r.fluid() == FluidKind.HOT_WATER && amount > 0) { depletion.computeIfPresent(r.id(), (id, used) -> Math.max(0, used - amount * 9L / 10)); setDirty(); }
    }
    public int replenishThermalWater(Reservoir r,int supplied){
        if(thermalFields.handles(r))return 0;
        if(supplied<=0||r.fluid()!=FluidKind.HOT_WATER)return 0;int accepted=(int)Math.min(supplied,r.initialVolumeMb()-remaining(r));if(accepted<=0)return 0;
        var pocket=artificialThermal.get(r.id());if(pocket==null)depletion.computeIfPresent(r.id(),(id,used)->Math.max(0,used-accepted));else pocket.waterStock+=accepted;setDirty();return accepted;
    }
    public void discoverCore(RockType rock) { if (cores.add(rock)) setDirty(); }
    public boolean sedimentaryResearch() { return !surveys.isEmpty() && cores.containsAll(EnumSet.of(RockType.SANDSTONE, RockType.SHALE, RockType.LIMESTONE)); }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.merge(original.copy());
        tag.putInt("generationVersion",generationVersion);
        tag.putInt("deepCrustVersion",deepCrustVersion);
        ListTag w = new ListTag(); wells.forEach((key, value) -> { CompoundTag t = value.save(); t.putLong("site", key); w.add(t); }); tag.put("wells", w);
        ListTag s = new ListTag(); surveys.forEach((key, value) -> { CompoundTag t = value.save(); t.putLong("cell", key); s.add(t); }); tag.put("surveys", s);
        ListTag d = new ListTag(); depletion.forEach((key, value) -> { CompoundTag t = new CompoundTag(); t.putString("reservoir", key); t.putLong("used", value); d.add(t); }); tag.put("depletion", d);
        ListTag c = new ListTag(); cores.forEach(rock -> c.add(StringTag.valueOf(rock.name()))); tag.put("cores", c);
        ListTag o=new ListTag();observations.forEach((key,value)->{var t=value.save();t.putLong("cell",key);o.add(t);});tag.put("observations",o);
        ListTag nodes=new ListTag();research.forEach(n->nodes.add(StringTag.valueOf(n)));tag.put("engineeringResearch",nodes);
        measurements.save(tag);
        ListTag con=new ListTag();connectivity.forEach((key,value)->{var t=new CompoundTag();t.putString("reservoir",key);t.putDouble("value",value);con.add(t);});tag.put("connectivity",con);
        ListTag pockets=new ListTag();artificialThermal.values().forEach(r->pockets.add(r.save()));tag.put("artificialThermal",pockets);ListTag heat=new ListTag();thermalHeatUsed.forEach((id,used)->{var t=new CompoundTag();t.putString("reservoir",id);t.putLong("used",used);heat.add(t);});tag.put("thermalHeatUsed",heat);
        if(opaqueThermalFields!=null)tag.put("thermalFields",opaqueThermalFields.copy());else if(thermalFields.persistent())tag.put("thermalFields",thermalFields.save());return tag;
    }
    public static GeologySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        GeologySavedData data = new GeologySavedData(tag.contains("generationVersion")?tag.getInt("generationVersion"):1,
            tag.contains("deepCrustVersion")?tag.getInt("deepCrustVersion"):DeepCrustProfile.LEGACY_VERSION);
        data.original=tag.copy();
        if(tag.contains("thermalFields")){if(tag.contains("thermalFields",Tag.TAG_COMPOUND))data.thermalFields.load(tag.getCompound("thermalFields"));else{data.opaqueThermalFields=tag.get("thermalFields").copy();var opaque=new CompoundTag();opaque.put("unrecognizedPayload",data.opaqueThermalFields.copy());data.thermalFields.load(opaque);}}
        for (Tag value : tag.getList("wells", Tag.TAG_COMPOUND)) { CompoundTag t = (CompoundTag) value; data.wells.put(t.getLong("site"), Borehole.load(t)); }
        for (Tag value : tag.getList("surveys", Tag.TAG_COMPOUND)) { CompoundTag t = (CompoundTag) value; data.surveys.put(t.getLong("cell"), SurveyRecord.load(t)); }
        for (Tag value : tag.getList("depletion", Tag.TAG_COMPOUND)) { CompoundTag t = (CompoundTag) value; data.depletion.put(t.getString("reservoir"), Math.max(0, t.getLong("used"))); }
        for (Tag value : tag.getList("cores", Tag.TAG_STRING)) { try { data.cores.add(RockType.valueOf(value.getAsString())); } catch (IllegalArgumentException ignored) {} }
        for(Tag value:tag.getList("observations",Tag.TAG_COMPOUND)){var t=(CompoundTag)value;data.observations.put(t.getLong("cell"),SurveyObservation.load(t));}
        for(Tag value:tag.getList("engineeringResearch",Tag.TAG_STRING))data.research.add(value.getAsString());
        data.measurements.load(tag);
        for(Tag value:tag.getList("connectivity",Tag.TAG_COMPOUND)){var t=(CompoundTag)value;double v=t.getDouble("value");if(Double.isFinite(v))data.connectivity.put(t.getString("reservoir"),Math.clamp(v,.25,1));}
        for(Tag value:tag.getList("artificialThermal",Tag.TAG_COMPOUND)){var r=ArtificialThermalReservoir.load((CompoundTag)value);if(!r.reservoir.id().isBlank())data.artificialThermal.put(r.reservoir.id(),r);}
        for(Tag value:tag.getList("thermalHeatUsed",Tag.TAG_COMPOUND)){var t=(CompoundTag)value;data.thermalHeatUsed.put(t.getString("reservoir"),Math.max(0,t.getLong("used")));}
        return data;
    }
}
