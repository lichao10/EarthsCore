package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.drilling.CasingSafety;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import com.liulichaoxi.earthscore.telemetry.TelemetryData;
import com.liulichaoxi.earthscore.world.DeepLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import java.util.*;
import java.util.function.Predicate;

/** Typed projects are certified from acquired records, never just a global depth/research mask. */
public final class ScientificProjects {
    public static boolean workbench(MachineKind kind){return kind==MachineKind.ENGINEERING_CONSOLE||kind==MachineKind.GEOLOGICAL_TERMINAL||kind==MachineKind.MISSION_CONTROL;}
    private static ScientificData.Goal goal(String key,List<CompoundTag> records,int target){return new ScientificData.Goal(key,records.size(),target,records);}
    private static List<CompoundTag> filter(List<CompoundTag> rows,Predicate<CompoundTag> predicate){return rows.stream().filter(predicate).toList();}
    private static boolean rock(CompoundTag t,RockType... rocks){return Arrays.stream(rocks).anyMatch(r->t.getString("rock").equals(r.name()));}
    private static boolean depthMatchesRock(CompoundTag t){int depth=t.getInt("depth");try{return switch(RockType.valueOf(t.getString("rock"))){case PERIDOTITE->depth>=5000&&depth<410000;case RINGWOODITE->depth>=410000&&depth<660000;case BRIDGMANITE,FERROPERICLASE,POST_PEROVSKITE->depth>=660000&&depth<EarthProfile.OUTER_CORE_TOP;case LIQUID_IRON_NICKEL->depth>=EarthProfile.OUTER_CORE_TOP&&depth<EarthProfile.INNER_CORE_TOP;case IRON_NICKEL->depth>=EarthProfile.INNER_CORE_TOP&&depth<=EarthProfile.RADIUS;case ECLOGITE->depth>=5000&&depth<660000;default->depth>=0&&depth<660000;};}catch(IllegalArgumentException ignored){return false;}}
    private static List<CompoundTag> distinctRock(List<CompoundTag> rows){var byRock=new LinkedHashMap<String,CompoundTag>();for(var row:rows)byRock.putIfAbsent(row.getString("rock"),row);return List.copyOf(byRock.values());}
    private static List<ScientificData.Goal> storedGoals(ScientificData.Project project){
        var goals=new ArrayList<ScientificData.Goal>();
        for(var value:project.proofs){var proof=(CompoundTag)value;var sources=new ArrayList<CompoundTag>();for(var source:proof.getList("sources",Tag.TAG_COMPOUND))sources.add(((CompoundTag)source).copy());goals.add(new ScientificData.Goal(proof.getString("key"),proof.getInt("value"),proof.getInt("required"),List.copyOf(sources)));}
        return List.copyOf(goals);
    }
    private static boolean archiveRock(CompoundTag source,int version){return ScientificProjectType.archiveRocks(version).stream().anyMatch(r->source.getString("rock").equals(r.name()));}
    private static boolean archiveRealm(CompoundTag source,int version){return ScientificProjectType.archiveRealms(version).stream().anyMatch(r->source.getInt("layer")==r.savedId());}
    /** The final archive uses sparse acquired records and its fixed catalogue, never the current enum universe. */
    public static List<ScientificData.Goal> assessArchive(ScientificData data,ScientificData.Project project){
        if(project.type!=ScientificProjectType.EARTH_ARCHIVE)throw new IllegalArgumentException("Not an Earth Archive");
        if(project.bound())return storedGoals(project);
        if(!project.type.supportsRequirements(project.requirementsVersion))return List.of();
        int version=project.requirementsVersion;var goals=new ArrayList<ScientificData.Goal>();
        for(var type:ScientificProjectType.archiveProjects(version)){
            var signed=data.completed().stream().filter(p->p.type==type&&p.requirementsVersion==version).map(p->{var t=new CompoundTag();t.putUUID("project",p.id);t.putString("type",p.type.name());t.putInt("requirementsVersion",p.requirementsVersion);t.putLong("completed",p.completed);return t;}).toList();
            goals.add(goal("certified_"+type.id(),signed,1));
        }
        var analyses=filter(data.analyses(project),t->depthMatchesRock(t)&&archiveRock(t,version));
        goals.add(goal("all_field_rocks",distinctRock(analyses),ScientificProjectType.archiveRocks(version).size()));
        var realms=new LinkedHashMap<Integer,CompoundTag>();for(var visit:data.visits(project))if(archiveRealm(visit,version))realms.putIfAbsent(visit.getInt("layer"),visit);
        goals.add(goal("four_survival_realms",List.copyOf(realms.values()),ScientificProjectType.archiveRealms(version).size()));
        return List.copyOf(goals);
    }
    /** New certificates must match their version's complete keys, targets and original archive membership. */
    static boolean validCompletion(ScientificData.Project project,List<ScientificData.Goal> goals){
        int version=project.requirementsVersion;if(!project.type.supportsRequirements(version))return false;
        var required=project.type.goalRequirements(version);if(goals.size()!=required.size())return false;var seen=new HashSet<String>();
        for(var goal:goals){
            var target=required.get(goal.key());if(target==null||goal.required()!=target||!seen.add(goal.key())||!goal.done()||goal.sources().isEmpty())return false;
            if(project.type!=ScientificProjectType.EARTH_ARCHIVE)continue;
            if(goal.key().equals("all_field_rocks")&&distinctRock(filter(goal.sources(),t->depthMatchesRock(t)&&archiveRock(t,version))).size()<target)return false;
            if(goal.key().equals("four_survival_realms")&&goal.sources().stream().filter(t->archiveRealm(t,version)).map(t->t.getInt("layer")).distinct().count()<target)return false;
            if(goal.key().startsWith("certified_")&&goal.sources().stream().noneMatch(t->t.hasUUID("project")&&("certified_"+t.getString("type").toLowerCase(Locale.ROOT)).equals(goal.key())))return false;
        }
        return true;
    }
    private static CompoundTag surveySource(com.liulichaoxi.earthscore.survey.SurveyEvidence evidence){var t=evidence.save();t.putString("dimension",Level.OVERWORLD.location().toString());t.putInt("x",evidence.instrument().getX());t.putInt("z",evidence.instrument().getZ());return t;}
    public static List<ScientificData.Goal> assess(ServerLevel level,ScientificData.Project project){
        if(project.bound())return storedGoals(project);
        if(!project.type.supportsRequirements(project.requirementsVersion))return List.of();
        var data=ScientificData.get(level);var surface=level.getServer().overworld();var geology=GeologySavedData.get(surface);var analyses=filter(data.analyses(project),ScientificProjects::depthMatchesRock);
        if(project.channel!=null){var telemetry=TelemetryData.get(level);for(var observation:telemetry.received(project.channel))telemetry.receivedAt(observation.id()).ifPresent(time->data.receive(surface,project.channel,observation,time));}
        var points=filter(data.points(project),ScientificProjects::depthMatchesRock);var goals=new ArrayList<ScientificData.Goal>();
        switch(project.type){
            case CRUST_SURVEY->{
                var readings=geology.evidence(project.x,project.z).stream().filter(e->e.confidence()>=25).collect(java.util.stream.Collectors.toMap(e->e.method(),e->e,(a,b)->a.confidence()>=b.confidence()?a:b));
                goals.add(goal("four_methods",readings.values().stream().map(ScientificProjects::surveySource).toList(),4));
                goals.add(goal("sedimentary_analysis",filter(analyses,t->rock(t,RockType.SANDSTONE,RockType.SHALE,RockType.LIMESTONE)&&t.getInt("depth")<5000),1));
                goals.add(goal("basement_analysis",filter(analyses,t->rock(t,RockType.GRANITE,RockType.BASALT,RockType.GNEISS,RockType.SCHIST)&&t.getInt("depth")>=5000&&t.hasUUID("well")),1));
            }
            case MOHO_PROJECT->{
                var methods=geology.evidence(project.x,project.z).stream().filter(e->e.confidence()>=25&&(e.method()==com.liulichaoxi.earthscore.survey.SurveyMethod.SEISMIC||e.method()==com.liulichaoxi.earthscore.survey.SurveyMethod.GRAVITY)).collect(java.util.stream.Collectors.toMap(e->e.method(),e->e,(a,b)->a));
                goals.add(goal("moho_methods",methods.values().stream().map(ScientificProjects::surveySource).toList(),2));
                var wells=geology.nearbyWells(project.x,project.z).stream().filter(e->Math.floorDiv(e.x(),128)==Math.floorDiv(project.x,128)&&Math.floorDiv(e.z(),128)==Math.floorDiv(project.z,128)).filter(e->{var w=e.well();var c=geology.column(surface.getSeed(),e.x(),e.z());int depth=(int)c.province().mohoDepthMetres()+1000;return w.depth>=depth&&w.casingDepth>=depth&&w.drillPipeDepth>=depth&&!w.status.failed()&&CasingSafety.warning(w,c)==null;}).toList();
                goals.add(goal("rated_moho_well",wells.stream().map(e->{var t=new CompoundTag();t.putUUID("well",e.well().id);t.putInt("x",e.x());t.putInt("z",e.z());t.putInt("depth",(int)e.well().depth);t.putString("dimension",Level.OVERWORLD.location().toString());return t;}).toList(),1));
                goals.add(goal("moho_mantle_core",filter(analyses,t->rock(t,RockType.PERIDOTITE)&&t.hasUUID("well")&&wells.stream().anyMatch(w->w.well().id.equals(t.getUUID("well")))),1));
            }
            case THERMAL_PROJECT->{
                var energy=data.energy(project);var record=energy.isEmpty()?new CompoundTag():energy.getFirst();
                for(var requirement:new Object[][]{{"thermal_production","producedWater",1000},{"heat_exchange","exchangedWater",1000},{"turbine_generation","electrical",90000},{"working_water_return","condensedWater",1000}})goals.add(new ScientificData.Goal((String)requirement[0],(int)Math.min(Integer.MAX_VALUE,record.getLong((String)requirement[1])),(int)requirement[2],energy));
                var wells=record.getList("wells",Tag.TAG_COMPOUND);goals.add(goal("thermal_analysis",filter(analyses,t->t.getInt("depth")>=2500&&rock(t,RockType.GRANITE,RockType.BASALT,RockType.GNEISS,RockType.SCHIST)&&t.hasUUID("well")&&wells.stream().anyMatch(v->((CompoundTag)v).hasUUID("well")&&((CompoundTag)v).getUUID("well").equals(t.getUUID("well")))),1));
            }
            case MANTLE_ENGINEERING->{
                for(var r:new RockType[]{RockType.PERIDOTITE,RockType.RINGWOODITE,RockType.BRIDGMANITE}){
                    goals.add(goal("field_"+r.id(),filter(analyses,t->rock(t,r)),1));goals.add(goal("received_"+r.id(),filter(points,t->rock(t,r)&&t.getInt("integrity")>=50),1));
                }
                var experiments=data.experiments(project);goals.add(goal("phase_material_experiment",filter(experiments,t->t.getString("recipe").equals("earths_core:hpht_phase_ceramic")&&rock(t,RockType.RINGWOODITE)&&t.getInt("temperature")>=1450&&t.getInt("pressure")>=14000),1));
                goals.add(goal("core_shield_experiment",filter(experiments,t->t.getString("recipe").equals("earths_core:hpht_core_shield")&&rock(t,RockType.BRIDGMANITE)&&t.getInt("temperature")>=1750&&t.getInt("pressure")>=24000),1));
            }
            case INNER_CORE_EXPEDITION->{
                goals.add(goal("received_liquid_core",filter(points,t->rock(t,RockType.LIQUID_IRON_NICKEL)&&t.getInt("depth")>=EarthProfile.OUTER_CORE_TOP&&t.getInt("depth")<EarthProfile.INNER_CORE_TOP&&t.getInt("integrity")>=50),1));
                goals.add(goal("received_solid_core",filter(points,t->rock(t,RockType.IRON_NICKEL)&&t.getInt("depth")>=EarthProfile.INNER_CORE_TOP&&t.getInt("integrity")>=50),1));
                goals.add(goal("received_center",filter(points,t->rock(t,RockType.IRON_NICKEL)&&t.getInt("depth")==EarthProfile.RADIUS&&t.getInt("integrity")>=50),1));
                goals.add(goal("liquid_core_analysis",filter(analyses,t->rock(t,RockType.LIQUID_IRON_NICKEL)),1));goals.add(goal("solid_core_analysis",filter(analyses,t->rock(t,RockType.IRON_NICKEL)),1));
                goals.add(goal("survival_center_visit",filter(data.visits(project),t->t.getInt("layer")==DeepLayer.INNER_CORE.savedId()&&t.getInt("depth")==EarthProfile.RADIUS),1));
                for(var receipt:TelemetryData.get(level).habitats(project.channel))if(receipt.hasUUID("node"))data.base(level,project.channel,receipt.getUUID("node"),receipt);
                var bases=data.bases(project).stream().filter(t->t.getString("dimension").equals(DeepLayer.INNER_CORE.dimension().location().toString())).toList();
                goals.add(goal("received_inner_base",bases,1));
            }
            case EARTH_ARCHIVE->goals.addAll(assessArchive(data,project));
            case WELL_CONTROL,HYDROCARBON_PROJECT->goals.addAll(EngineeringWorkProjects.assess(surface,project,analyses));
        }
        return List.copyOf(goals);
    }
    private static Optional<UUID> channel(EngineeringMenu menu,ServerPlayer player){var data=TelemetryData.get(player.serverLevel());var token=menu.machine.inventory.getStackInSlot(1);if(token.is(ModContent.TELEMETRY_LINKER.get())){var tag=token.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();if(tag.hasUUID("earths_core_channel")&&data.exists(tag.getUUID("earths_core_channel"))&&data.grant(tag.getUUID("earths_core_channel"),player.getUUID()))return Optional.of(tag.getUUID("earths_core_channel"));}var id=menu.machine.telemetry.channel;return data.permitted(id,player.getUUID())?Optional.of(id):Optional.empty();}
    private static boolean fail(EngineeringMenu menu,int state){menu.scienceAction=state;return false;}
    public static boolean apply(Player actor,EngineeringMenu menu,int action,UUID selected,String text,int value){
        if(!(actor instanceof ServerPlayer player)||!workbench(menu.kind())&&action!=5||player.isSpectator()&&action!=5)return fail(menu,1);var data=ScientificData.get(player.serverLevel());var host=menu.machine;long now=player.serverLevel().getServer().overworld().getGameTime();
        if(action==5&&selected.equals(new UUID(0,0))){menu.scienceSelection=null;menu.scienceAction=0;return true;}
        if(action==4){
            if(!player.serverLevel().dimension().equals(Level.OVERWORLD)||value<0||value>=ScientificProjectType.values().length)return fail(menu,1);var type=ScientificProjectType.values()[value];var channel=type.channelRequired()?channel(menu,player).orElse(null):null;if(type.channelRequired()&&channel==null)return fail(menu,3);
            var p=host.getBlockPos();var old=data.existing(type,p.getX(),p.getZ(),channel);if(old.isPresent()){menu.scienceSelection=old.get().id;menu.scienceAction=10;return true;}
            if(!host.inventory.getStackInSlot(0).is(Items.PAPER)||host.energy.getEnergyStored()<com.liulichaoxi.earthscore.machine.MachineBlockEntity.powerCost(250))return fail(menu,2);
            var created=data.create(type,p.getX(),p.getZ(),player.getUUID(),channel,now);if(created.isEmpty())return fail(menu,9);host.energy.consume(com.liulichaoxi.earthscore.machine.MachineBlockEntity.powerCost(250));host.inventory.extractItem(0,1,false);menu.scienceSelection=created.get().id;menu.scienceAction=10;return true;
        }
        if(action==7){
            var report=host.inventory.getStackInSlot(0);if(!report.is(ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get()))return fail(menu,8);var origin=SampleProvenance.origin(report);if(origin.isEmpty())return fail(menu,8);var original=player.serverLevel().getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,origin.get().dimension()));if(original==null||!GeologySavedData.get(original).analyzedCell(origin.get().x(),origin.get().z()).contains(origin.get().rock()))return fail(menu,8);
            var out=report.copyWithCount(1);if(!host.canAcceptOutputs(out))return fail(menu,6);if(host.energy.getEnergyStored()<com.liulichaoxi.earthscore.machine.MachineBlockEntity.powerCost(200))return fail(menu,2);if(!data.analysis(player.serverLevel(),out))return fail(menu,8);host.energy.consume(com.liulichaoxi.earthscore.machine.MachineBlockEntity.powerCost(200));host.inventory.extractItem(0,1,false);host.addOutput(out);menu.scienceAction=10;return true;
        }
        var project=data.visible(player,host.getBlockPos()).stream().filter(p->p.id.equals(selected)).findFirst();if(project.isEmpty())return fail(menu,3);var p=project.get();menu.scienceSelection=p.id;
        if(action==5){menu.scienceAction=0;return true;}
        if(action==8){data.rename(p,text);menu.scienceAction=10;return true;}
        if(action!=6)return false;if(p.bound())return fail(menu,7);if(!p.type.supportsRequirements(p.requirementsVersion))return fail(menu,1);var goals=assess(player.serverLevel(),p);if(goals.stream().anyMatch(g->!g.done()))return fail(menu,4);
        var blank=host.inventory.getStackInSlot(1);var binderData=blank.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!blank.is(ModContent.PROJECT_DOSSIER.get())||binderData.contains("earths_core_dossier")||binderData.contains(com.liulichaoxi.earthscore.logging.KnownSectionDocuments.ITEM_TAG))return fail(menu,5);
        int fee=com.liulichaoxi.earthscore.machine.MachineBlockEntity.powerCost(2000);if(host.energy.getEnergyStored()<fee)return fail(menu,2);var out=new ItemStack(ModContent.PROJECT_DOSSIER.get());var document=p.save();var proof=new ListTag();goals.forEach(g->proof.add(g.save()));document.put("proofs",proof);document.putLong("completed",Math.max(1,now));var root=new CompoundTag();root.put("earths_core_dossier",document);out.set(DataComponents.CUSTOM_DATA,CustomData.of(root));out.set(DataComponents.CUSTOM_NAME,Component.translatable("science.earths_core.dossier_title",Component.translatable(p.type.key())));
        if(!host.canAcceptOutputs(out))return fail(menu,6);if(!data.complete(p,goals,now))return fail(menu,7);host.energy.consume(fee);host.inventory.extractItem(1,1,false);host.addOutput(out);ExpeditionMilestones.certified(player,p);menu.scienceAction=10;return true;
    }
    private ScientificProjects(){}
}
