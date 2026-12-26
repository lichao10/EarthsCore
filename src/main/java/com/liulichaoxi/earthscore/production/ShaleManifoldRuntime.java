package com.liulichaoxi.earthscore.production;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.production.ShaleDevelopmentData.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import java.util.*;

/** A real server workstation binds a saved well, without chunk loading or automatic rebinding after replacement. */
public final class ShaleManifoldRuntime {
    public static final int START_STOP=70,SELECT=71,DIRECTION=72,MAINTAIN=73,DATA_BEGIN=198,DATA_END=224;
    public enum Status {IDLE,PAUSED,WORKING,NO_WELL,SURFACE_ONLY,UNLOADED,WELL_CHANGED,MISSING_BOP,FOUNDATION,VERSION,NO_OPERATOR}
    private static final Direction[] DIRECTIONS={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private final MachineBlockEntity host;
    private UUID well;
    private BlockPos target;
    private int direction,observedProducts;
    private boolean running,readOnly;
    private Status status=Status.IDLE;
    private Result result=Result.WAITING;
    private long lastAction=Long.MIN_VALUE;
    private CompoundTag original=new CompoundTag();
    public ShaleManifoldRuntime(MachineBlockEntity host){this.host=Objects.requireNonNull(host);}
    public Status status(){return status;}
    public Result result(){return result;}
    public boolean running(){return running;}
    public Optional<UUID> selectedId(){return Optional.ofNullable(well);}
    public Optional<BlockPos> selectedPos(){return Optional.ofNullable(target);}
    private boolean surface(){return host.getLevel() instanceof ServerLevel level&&level.dimension().equals(Level.OVERWORLD);}
    private boolean present(){return host.getLevel() instanceof ServerLevel l&&!host.isRemoved()&&l.isLoaded(host.getBlockPos())&&l.getBlockEntity(host.getBlockPos())==host;}
    private ShaleDevelopmentData data(){return ShaleDevelopmentData.get(host.serverLevel());}
    public Snapshot snapshot(){return surface()&&well!=null?data().snapshot(well).orElse(null):null;}
    private boolean fail(Status reason){status=reason;host.setChanged();return false;}
    private boolean permitted(Player p){return p instanceof ServerPlayer&&p.level()==host.getLevel()&&p.isAlive()&&!p.isSpectator()
        &&p.distanceToSqr(host.getBlockPos().getCenter())<=64&&present();}
    private static boolean headKind(MachineBlockEntity m){return m.kind()==MachineKind.WELLHEAD||m.kind()==MachineKind.PRODUCTION_WELLHEAD;}
    public List<MachineBlockEntity> candidates(){
        if(readOnly||!surface()||!present())return List.of();var level=host.serverLevel();var choices=new ArrayList<MachineBlockEntity>();
        for(var p:BlockPos.betweenClosed(host.getBlockPos().offset(-8,-1,-8),host.getBlockPos().offset(8,1,8))){
            if(p.distSqr(host.getBlockPos())>64||!level.getWorldBorder().isWithinBounds(p)||!level.isLoaded(p))continue;
            if(level.getBlockEntity(p) instanceof MachineBlockEntity m&&headKind(m)&&GeologySavedData.get(level).existingWell(p.getX(),p.getZ()).filter(w->w.depth>0).isPresent())choices.add(m);
        }
        choices.sort(Comparator.comparingDouble((MachineBlockEntity m)->m.getBlockPos().distSqr(host.getBlockPos())).thenComparingLong(m->m.getBlockPos().asLong()));return List.copyOf(choices);
    }
    public MachineBlockEntity selected(){
        if(!surface()||!present()||well==null||target==null||target.distSqr(host.getBlockPos())>64)return null;
        var level=host.serverLevel();if(!level.getWorldBorder().isWithinBounds(target)||!level.isLoaded(target))return null;
        if(!(level.getBlockEntity(target) instanceof MachineBlockEntity m)||!headKind(m))return null;
        return GeologySavedData.get(level).existingWell(target.getX(),target.getZ()).filter(w->w.id.equals(well)).isPresent()?m:null;
    }
    private static boolean foundation(MachineBlockEntity m){var level=m.serverLevel();var p=m.getBlockPos().below();
        return level.isLoaded(p)&&level.getFluidState(p).isEmpty()&&level.getBlockState(p).isFaceSturdy(level,p,Direction.UP);}
    public boolean structure(){var head=selected();return head!=null&&foundation(host)&&foundation(head)&&Arrays.stream(DIRECTIONS).anyMatch(d->{
        var p=head.getBlockPos().relative(d);return host.serverLevel().isLoaded(p)&&host.serverLevel().getBlockState(p).is(ModContent.BOP.get());});}
    private MachineBlockEntity ready(){
        if(readOnly){fail(Status.VERSION);return null;}if(!surface()){fail(Status.SURFACE_ONLY);return null;}
        if(!present()){fail(Status.UNLOADED);return null;}if(data().readOnly()){fail(Status.VERSION);return null;}
        if(target!=null&&!host.serverLevel().isLoaded(target)){fail(Status.UNLOADED);return null;}
        var head=selected();if(head==null){fail(well==null?Status.NO_WELL:Status.WELL_CHANGED);return null;}
        if(!foundation(host)||!foundation(head)){fail(Status.FOUNDATION);return null;}
        if(!structure()){fail(Status.MISSING_BOP);return null;}return head;
    }
    private Worksite work(){var s=snapshot();return new Worksite(host,host.plant.tank(s!=null&&s.flowback()>0?1:2));}
    public boolean acceptsItem(int slot,ItemStack stack){
        if(slot==1)return MachineBlockEntity.isBit(stack)&&stack.isDamageableItem();if(slot!=0)return false;
        if(!(host.getLevel() instanceof ServerLevel))return stack.is(ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe").get())||stack.is(Items.GRAVEL)||stack.is(ModContent.REPAIR_KIT.get());
        var s=snapshot();
        if(s==null||s.steps()<32)return stack.is(ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe").get());
        if(s.fractures()<4)return stack.is(Items.GRAVEL);
        return s.wear()>0&&stack.is(ModContent.REPAIR_KIT.get());
    }
    public boolean button(Player player,int action){
        if(!(host.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread()||!permitted(player))return false;
        if(readOnly)return fail(Status.VERSION);
        if(action<START_STOP||action>MAINTAIN)return false;
        long now=level.getGameTime();if(lastAction==now)return false;lastAction=now;
        if(action==START_STOP&&running){running=false;status=Status.PAUSED;host.setChanged();return true;}
        if(action==SELECT){
            if(running)return false;var choices=candidates();if(choices.isEmpty())return fail(Status.NO_WELL);
            int index=-1;for(int i=0;i<choices.size();i++)if(choices.get(i).getBlockPos().equals(target)&&choices.get(i).well().id.equals(well)){index=i;break;}
            var head=choices.get((index+1)%choices.size());if(!Objects.equals(well,head.well().id))observedProducts=0;well=head.well().id;target=head.getBlockPos().immutable();var saved=snapshot();
            if(saved!=null)direction=Arrays.asList(DIRECTIONS).indexOf(saved.direction());status=Status.IDLE;result=Result.WAITING;host.setChanged();return true;
        }
        if(action==DIRECTION){if(running||snapshot()!=null)return false;direction=(direction+1)%4;host.setChanged();return true;}
        var head=ready();if(head==null)return false;
        if(action==MAINTAIN){result=data().maintain(head,work());host.setChanged();return result==Result.MAINTAINED;}
        host.setEnabled(true);
        var saved=snapshot();
        if(saved==null){result=data().begin(head,DIRECTIONS[direction],work());if(result!=Result.STARTED){status=Status.WORKING;host.setChanged();return false;}}
        else direction=Arrays.asList(DIRECTIONS).indexOf(saved.direction());
        running=true;status=Status.WORKING;host.setChanged();return true;
    }
    public void tick(){
        if(!running)return;var head=ready();if(head==null)return;
        if(!host.enabled()){status=Status.PAUSED;return;}
        var s=snapshot();if(s==null){running=false;fail(Status.WELL_CHANGED);return;}
        result=s.wear()>=120?data().maintain(head,work()):data().advance(head,work());status=Status.WORKING;
        if(result==Result.PRODUCING){
            // Identify only actual paid fluid observed in this device, never query generated source potential for UI.
            var fluid=host.plant.tank(2).getFluid();var tag=fluid.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
            if(!fluid.isEmpty()&&tag.getString("source").equals("shale"))observedProducts|=com.liulichaoxi.earthscore.energy.ProductionFluids.composition(fluid).oil()>0?1:2;
        }
        if(EnumSet.of(Result.DRILLING,Result.FRACTURING,Result.FLOWBACK,Result.PRODUCING,Result.MAINTAINED).contains(result))host.recordGeneration(1);
        host.setChanged();
    }
    private static int word(long value,int shift){return (int)(Math.min(Integer.MAX_VALUE,Math.max(0,value))>>>shift)&65535;}
    public int menuValue(int index){var s=snapshot();return switch(index){
        case 198->status.ordinal();case 199->result.ordinal();case 200->s==null?0:s.depth();case 201->s==null?0:s.steps();case 202->s==null?0:s.fractures();case 203->s==null?0:s.flowback();case 204->s==null?0:s.wear();case 205->Math.floorMod(direction,4);
        case 206->well==null?0:1;case 207->target==null?0:target.getX()&65535;case 208->target==null?0:target.getX()>>>16;case 209->target==null?0:target.getZ()&65535;case 210->target==null?0:target.getZ()>>>16;
        case 211->s==null?0:1;case 212->running?1:0;case 213->structure()?1:0;case 214->Config.INFINITE_RESERVOIRS.get()?1:0;
        case 215->s==null?0:word(s.paidFE(),0);case 216->s==null?0:word(s.paidFE(),16);case 217->s==null?0:word(s.produced(),0);case 218->s==null?0:word(s.produced(),16);case 219->s==null?0:(int)s.returnedWater();case 220->s==null?0:(int)Math.min(65535,s.maintenance());
        case 221->readOnly||surface()&&data().readOnly()?0:1;case 222->s==null||s.steps()<32?0:s.fractures()<4?1:s.wear()>0?2:3;case 223->observedProducts;default->0;};}
    public CompoundTag save(){
        if(readOnly)return original.copy();var t=original.copy();t.putInt("schemaVersion",1);if(well!=null)t.putUUID("well",well);if(target!=null)t.putLong("target",target.asLong());
        t.putInt("direction",direction);t.putInt("observedProducts",observedProducts);t.putBoolean("running",running);t.putInt("status",status.ordinal());t.putInt("result",result.ordinal());return t;
    }
    public void load(CompoundTag tag){
        original=tag.copy();if(tag.isEmpty())return;
        if(tag.getInt("schemaVersion")!=1||!tag.contains("schemaVersion",Tag.TAG_INT)||!tag.contains("direction",Tag.TAG_INT)||!tag.contains("running",Tag.TAG_BYTE)
                ||tag.contains("well")&&!tag.hasUUID("well")||tag.contains("target")&&!tag.contains("target",Tag.TAG_LONG)||tag.hasUUID("well")!=tag.contains("target",Tag.TAG_LONG)
                ||tag.getInt("direction")<0||tag.getInt("direction")>=4||tag.getBoolean("running")&&!tag.hasUUID("well")){readOnly=true;status=Status.VERSION;return;}
        if(tag.contains("observedProducts")&&(!tag.contains("observedProducts",Tag.TAG_INT)||tag.getInt("observedProducts")<0||tag.getInt("observedProducts")>3||tag.getInt("observedProducts")>0&&!tag.hasUUID("well"))){readOnly=true;status=Status.VERSION;return;}
        well=tag.hasUUID("well")?tag.getUUID("well"):null;target=well==null?null:BlockPos.of(tag.getLong("target"));direction=tag.getInt("direction");running=tag.getBoolean("running");
        observedProducts=tag.getInt("observedProducts");
        if(target!=null&&(Math.abs((long)target.getX())>29_999_700||Math.abs((long)target.getZ())>29_999_700)){readOnly=true;running=false;status=Status.VERSION;return;}
        status=Status.values()[Math.clamp(tag.getInt("status"),0,Status.values().length-1)];result=Result.values()[Math.clamp(tag.getInt("result"),0,Result.values().length-1)];
    }
}
