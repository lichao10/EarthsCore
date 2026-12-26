package com.liulichaoxi.earthscore.robotics;

import com.liulichaoxi.earthscore.drilling.CasingGrade;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import com.liulichaoxi.earthscore.telemetry.*;
import com.liulichaoxi.earthscore.world.DeepRealms;
import com.liulichaoxi.earthscore.world.DeepLayer;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemStackHandler;
import java.util.*;

/** Real colliding vehicle. Movement, work, permissions and resource accounting run on the server. */
public final class PressureRoverEntity extends Entity {
    public static final int IDLE=0,MOVING=1,COMPLETE=2,WORKING=3,BLOCKED=4,NO_POWER=5,NO_WATER=6,
            UNSAFE=7,OUTPUT_FULL=8,NO_DOCK=9,UNLOADED=10,NO_OPERATOR=11,DAMAGED=12,INVALID_TARGET=13;
    private static final EntityDataAccessor<Integer> STATUS=SynchedEntityData.defineId(PressureRoverEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POWER=SynchedEntityData.defineId(PressureRoverEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WATER=SynchedEntityData.defineId(PressureRoverEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LINER=SynchedEntityData.defineId(PressureRoverEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HEALTH=SynchedEntityData.defineId(PressureRoverEntity.class,EntityDataSerializers.INT);
    public static final class Power extends EnergyStorage {
        public Power(){super(64000,16000,16000);}
        public boolean pay(int amount){if(energy<amount)return false;energy-=amount;return true;}
        public void load(int stored){energy=Math.clamp(stored,0,capacity);}
    }
    public final Power energy=new Power();
    public final FluidTank coolant=new FluidTank(8000,fluid->fluid.getFluid()==Fluids.WATER);
    /** Slot zero is a physical carbide bit, followed by seven sample/cargo slots. */
    public final ItemStackHandler inventory=new ItemStackHandler(8);
    public UUID owner,channel,dock,taskId,operator,destinationNode;
    public BlockPos home,goal,target;
    public String expectedBlock="";
    public CasingGrade protection;
    public boolean phaseLiner;
    public boolean displayLiner(){return entityData.get(LINER);}
    public int coolantCost(){return DeepRealms.deep(level().dimension())?(phaseLiner?10:20):4;}
    public double integrity=100;
    public int state,task,phase,progress,stuckTicks;
    public int taskGenerationVersion=1,taskDeepCrustVersion=1;
    public long completedTasks;
    public final List<DeepObservation> observations=new ArrayList<>();
    private List<BlockPos> path=List.of();private int pathIndex,serviceIn;
    private int lerpSteps;private double lerpX,lerpY,lerpZ;private float lerpYaw;
    public PressureRoverEntity(EntityType<? extends PressureRoverEntity> type,Level level){super(type,level);}
    public boolean submersible(){return getType()==ModRovers.SUBMERSIBLE.get();}
    public Item vehicleItem(){return submersible()?ModContent.CORE_SUBMERSIBLE.get():ModContent.PRESSURE_ROVER.get();}
    @Override
    public boolean isPushedByFluid(net.neoforged.neoforge.fluids.FluidType type) {
        return !submersible() && type.canPushEntity(this);
    }
    public boolean traversable(BlockPos p){return level() instanceof ServerLevel l&&(submersible()?LoadedCoreNavigation.cell(l,p,home):LoadedRoverNavigation.ground(l,p));}
    private boolean supported(ServerLevel l){return submersible()?LoadedCoreNavigation.body(l,this,home):LoadedRoverNavigation.supported(l,this);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(STATUS,0);b.define(POWER,0);b.define(WATER,0);b.define(HEALTH,100);b.define(LINER,false);}
    public boolean permitted(Player p){return Objects.equals(owner,p.getUUID())||channel!=null&&level() instanceof ServerLevel l&&TelemetryData.get(l).permitted(channel,p.getUUID());}
    public int displayState(){return entityData.get(STATUS);}public int displayPower(){return entityData.get(POWER);}public int displayWater(){return entityData.get(WATER);}public int displayIntegrity(){return entityData.get(HEALTH);}
    @Override public boolean canBeCollidedWith(){return !isRemoved();}
    @Override public boolean isPickable(){return !isRemoved();}
    @Override public float maxUpStep(){return 1;}
    private boolean supportedTaskGeology(){return taskGenerationVersion==1&&taskDeepCrustVersion==1||taskGenerationVersion==2&&(taskDeepCrustVersion==1||taskDeepCrustVersion==2);}
    private GeologicalColumn columnAt(ServerLevel level,BlockPos pos){return task==1&&phase!=0?GeologyGenerator.generate(level.getSeed(),pos.getX(),pos.getZ(),taskGenerationVersion,taskDeepCrustVersion):GeologySavedData.get(level).column(level.getSeed(),pos.getX(),pos.getZ());}
    private static double depthAt(ServerLevel level,BlockPos pos,GeologicalColumn column){var layer=DeepLayer.at(level.dimension());return layer==null?0:layer.depth(column,pos.getY(),level);}
    public boolean ratingSafe(BlockPos pos){if(!(level() instanceof ServerLevel l))return false;if(!DeepRealms.deep(l.dimension()))return true;if(task==1&&phase!=0&&!supportedTaskGeology())return false;var c=columnAt(l,pos);double depth=depthAt(l,pos,c);return protection!=null&&protection!=CasingGrade.LEGACY&&c.temperatureAt(depth)<=protection.temperature()&&c.pressureAt(depth)<=protection.pressure();}
    public boolean navigate(BlockPos destination){if(!(level() instanceof ServerLevel l))return false;var route=submersible()?LoadedCoreNavigation.route(l,blockPosition(),destination,home):LoadedRoverNavigation.route(l,blockPosition(),destination);goal=destination.immutable();path=route.cells();pathIndex=Math.min(1,path.size());if(!route.found()){state=route.reason();return false;}stuckTicks=0;state=MOVING;return true;}
    public boolean arrived(){return goal!=null&&position().distanceToSqr(Vec3.atBottomCenterOf(goal))<.04;}
    public void stop(){path=List.of();goal=null;setDeltaMovement(Vec3.ZERO);state=IDLE;}
    public List<ItemStack> cargo(){var result=new ArrayList<ItemStack>();for(int i=1;i<8;i++)if(!inventory.getStackInSlot(i).isEmpty())result.add(inventory.getStackInSlot(i).copy());return result;}
    public boolean room(ItemStack stack){var remaining=stack.copy();for(int i=1;i<8;i++)remaining=inventory.insertItem(i,remaining,true);return remaining.isEmpty();}
    private void insert(ItemStack stack){var remaining=stack.copy();for(int i=1;i<8;i++)remaining=inventory.insertItem(i,remaining,false);if(!remaining.isEmpty())throw new IllegalStateException("Rover insertion must be preflighted");}
    public boolean begin(Player actor,int mode,BlockPos contact,BlockPos stand,String block,UUID destination){
        if(!(level() instanceof ServerLevel l)||phase!=0||!permitted(actor)||actor.isSpectator()||home==null||!l.mayInteract(actor,contact))return false;
        if(!ratingSafe(stand)||!ratingSafe(contact)){state=UNSAFE;return false;}
        if(mode<1||mode>2||stand.distManhattan(contact)!=1||!l.isLoaded(contact)||!BuiltInRegistries.BLOCK.getKey(l.getBlockState(contact).getBlock()).toString().equals(block))return false;
        if(submersible()&&(mode!=1||!l.getBlockState(contact).is(ModContent.CORE_MELT_BLOCK)||!l.getFluidState(contact).isSource())||!submersible()&&l.getBlockState(contact).is(ModContent.CORE_MELT_BLOCK))return false;
        if(mode==2&&(!(l.getBlockEntity(contact) instanceof MachineBlockEntity m)||destination==null||!destination.equals(m.telemetry.node)||!Objects.equals(channel,m.telemetry.channel)))return false;
        if(!navigate(stand)){goal=null;return false;}var geology=GeologySavedData.get(l);taskGenerationVersion=geology.generationVersion();taskDeepCrustVersion=geology.deepCrustVersion();task=mode;target=contact.immutable();expectedBlock=block;destinationNode=mode==2?destination:null;operator=actor.getUUID();taskId=UUID.randomUUID();progress=0;phase=1;serviceIn=0;return true;
    }
    public boolean returnHome(Player actor){if(!permitted(actor)||actor.isSpectator()||home==null||phase==0)return false;phase=3;progress=0;navigate(home);return true;}
    private boolean supplies(){if(integrity<50){state=DAMAGED;return false;}if(!ratingSafe(blockPosition())){state=UNSAFE;integrity=Math.max(0,integrity-.5);return false;}int fee=MachineBlockEntity.powerCost(80),water=coolantCost();if(energy.getEnergyStored()<fee){state=NO_POWER;return false;}if(coolant.getFluidAmount()<water){state=NO_WATER;return false;}energy.pay(fee);coolant.drain(water,FluidAction.EXECUTE);integrity=Math.max(0,integrity-.01);return true;}
    public MachineBlockEntity loadedDock(){if(!(level() instanceof ServerLevel l)||home==null||dock==null)return null;for(var d:Direction.Plane.HORIZONTAL){var p=home.relative(d);if(l.isLoaded(p)&&l.getBlockEntity(p) instanceof MachineBlockEntity m&&m.kind()==MachineKind.ROVER_DOCK&&m.telemetry.node.equals(dock)&&Objects.equals(m.telemetry.channel,channel))return m;}return null;}
    private void work(ServerLevel l){
        if(!supported(l)){state=BLOCKED;return;}
        if(target==null||!l.isLoaded(target)){state=UNLOADED;return;}
        var actor=operator==null?null:l.getServer().getPlayerList().getPlayer(operator);if(actor==null||actor.isSpectator()||actor.serverLevel()!=l||!permitted(actor)||!l.mayInteract(actor,target)){state=NO_OPERATOR;return;}
        if(position().distanceToSqr(Vec3.atCenterOf(target))>4||!BuiltInRegistries.BLOCK.getKey(l.getBlockState(target).getBlock()).toString().equals(expectedBlock)){state=INVALID_TARGET;return;}
        if(!ratingSafe(target)){state=UNSAFE;return;}
        if(task==2){
            if(!(l.getBlockEntity(target) instanceof MachineBlockEntity destination)||destination.kind()!=MachineKind.ROVER_DOCK||!destination.enabled()||!Objects.equals(destination.telemetry.channel,channel)||destinationNode==null||!destinationNode.equals(destination.telemetry.node)){state=INVALID_TARGET;return;}
            var goods=cargo();if(!destination.canAcceptOutputs(goods.toArray(ItemStack[]::new))){state=OUTPUT_FULL;return;}
            if(!energy.pay(MachineBlockEntity.powerCost(400))){state=NO_POWER;return;}goods.forEach(destination::addOutput);for(int i=1;i<8;i++)inventory.setStackInSlot(i,ItemStack.EMPTY);destination.setChanged();completedTasks++;phase=3;navigate(home);return;
        }
        var rock=DeepObservation.material(l.getBlockState(target));var bit=inventory.getStackInSlot(0);
        if(rock==null||(submersible()?(rock!=RockType.LIQUID_IRON_NICKEL||!l.getFluidState(target).isSource()||!bit.is(ModContent.EMPTY_CAN)):(rock==RockType.LIQUID_IRON_NICKEL||!bit.is(ModContent.CARBIDE_BIT)||bit.getDamageValue()>=bit.getMaxDamage()))){state=INVALID_TARGET;return;}
        if(!supportedTaskGeology()){state=INVALID_TARGET;return;}var column=columnAt(l,target);
        double depth=DeepRealms.deep(l.dimension())?depthAt(l,target,column):Math.max(0,l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,target.getX(),target.getZ())-1-target.getY());
        var sample=SampleProvenance.core(rock,l,target,depth,"robot_sampler",null);var root=sample.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();var provenance=root.getCompound("earths_core_sample");provenance.putInt("generationVersion",taskGenerationVersion);provenance.putInt("deepCrustVersion",taskDeepCrustVersion);provenance.putInt("y",target.getY());provenance.putUUID("robot",getUUID());provenance.putUUID("task",taskId);sample.set(DataComponents.CUSTOM_DATA,CustomData.of(root));
        if(!room(sample)){state=OUTPUT_FULL;return;}int fee=MachineBlockEntity.powerCost(400);if(energy.getEnergyStored()<fee){state=NO_POWER;return;}
        if(progress<5){energy.pay(fee);progress++;state=WORKING;return;}
        // Use the normal break protection hook before the final payment and actual world change.
        if(net.neoforged.neoforge.common.CommonHooks.fireBlockBreak(l,actor.gameMode.getGameModeForPlayer(),actor,target,l.getBlockState(target)).isCanceled()||!(submersible()?l.setBlockAndUpdate(target,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()):l.destroyBlock(target,false,this))){state=INVALID_TARGET;return;}
        energy.pay(fee);if(submersible())bit.shrink(1);else{bit.setDamageValue(bit.getDamageValue()+1);if(bit.getDamageValue()>=bit.getMaxDamage())inventory.setStackInSlot(0,ItemStack.EMPTY);}insert(sample);completedTasks++;
        observations.add(DeepObservation.measure(taskId,null,"robot_sampler",l.dimension().location(),target,(int)Math.round(depth),rock,column,(int)integrity,l.getServer().overworld().getGameTime(),l.getSeed()));while(observations.size()>16)observations.removeFirst();
        phase=3;navigate(home);
    }
    private void finishReturn(){var station=loadedDock();if(station==null){state=NO_DOCK;return;}var goods=cargo();if(!station.canAcceptOutputs(goods.toArray(ItemStack[]::new))){state=OUTPUT_FULL;return;}goods.forEach(station::addOutput);for(int i=1;i<8;i++)inventory.setStackInSlot(i,ItemStack.EMPTY);station.setChanged();phase=0;task=0;progress=0;state=COMPLETE;goal=null;path=List.of();}
    @Override public void tick(){
        super.tick();if(level().isClientSide){if(lerpSteps>0){setPos(getX()+(lerpX-getX())/lerpSteps,getY()+(lerpY-getY())/lerpSteps,getZ()+(lerpZ-getZ())/lerpSteps);setYRot(getYRot()+Mth.wrapDegrees(lerpYaw-getYRot())/lerpSteps);lerpSteps--;}return;}
        var l=(ServerLevel)level();if(!LoadedRoverNavigation.loaded(l,blockPosition())){state=UNLOADED;sync();return;}
        if(!submersible())move(MoverType.SELF,new Vec3(0,-.08,0));
        if(phase==0&&goal==null){sync();return;}
        if(task==1&&(phase==1||phase==2)&&!supportedTaskGeology()){state=INVALID_TARGET;sync();return;}
        if(serviceIn>0)serviceIn--;if(serviceIn==0){serviceIn=20;if(!supplies()){sync();return;}}
        if(!supported(l)){state=BLOCKED;path=List.of();sync();return;}
        if(state==NO_POWER||state==NO_WATER||state==UNSAFE||state==DAMAGED){if(serviceIn!=20){sync();return;}if(goal!=null)navigate(goal);else state=WORKING;}
        if(phase==2){if(serviceIn==20)work(l);sync();return;}
        if(phase==4){if(serviceIn==20)finishReturn();sync();return;}
        if(goal==null){state=NO_DOCK;sync();return;}
        if(arrived()){if(phase==1){phase=2;state=WORKING;goal=null;}else if(phase==3){phase=4;goal=null;finishReturn();}else stop();sync();return;}
        if(path.isEmpty()||pathIndex>=path.size()){if(serviceIn==20)navigate(goal);sync();return;}
        var next=path.get(pathIndex);if(!traversable(next)){path=List.of();state=!LoadedRoverNavigation.loaded(l,next)?UNLOADED:BLOCKED;sync();return;}if(!ratingSafe(next)){state=UNSAFE;sync();return;}
        var aim=Vec3.atBottomCenterOf(next);var horizontal=new Vec3(aim.x-getX(),0,aim.z-getZ());if(submersible()?aim.distanceToSqr(position())<.003:horizontal.lengthSqr()<.003&&Math.abs(aim.y-getY())<.2){pathIndex++;sync();return;}
        int cost=MachineBlockEntity.powerCost(submersible()?20:12);if(!energy.pay(cost)){state=NO_POWER;sync();return;}var delta=submersible()?aim.subtract(position()):horizontal;var direction=delta.normalize().scale(Math.min(.07,delta.length()));var before=position();move(MoverType.SELF,new Vec3(direction.x,submersible()?direction.y:-.08,direction.z));if(position().distanceToSqr(before)<.00001){if(++stuckTicks>30){state=BLOCKED;path=List.of();}}else stuckTicks=0;setYRot((float)(Mth.atan2(-direction.x,direction.z)*180/Math.PI));sync();
    }
    private void sync(){entityData.set(STATUS,state);entityData.set(POWER,energy.getEnergyStored());entityData.set(WATER,coolant.getFluidAmount());entityData.set(LINER,phaseLiner);entityData.set(HEALTH,(int)integrity);}
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){lerpX=x;lerpY=y;lerpZ=z;lerpYaw=yaw;lerpSteps=Math.max(1,steps);}
    public ItemStack packed(){var stack=new ItemStack(vehicleItem());var root=new CompoundTag();var tag=new CompoundTag();addAdditionalSaveData(tag);tag.putUUID("identity",getUUID());if(submersible())tag.putString("vehicleKind","core_submersible");root.put("earths_core_rover",tag);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(root));return stack;}
    public void unpack(CompoundTag tag){readAdditionalSaveData(tag);if(tag.hasUUID("identity"))setUUID(tag.getUUID("identity"));}
    public boolean recover(Player actor){if(!permitted(actor)||actor.isSpectator()||phase!=0||goal!=null)return false;var stack=packed();if(!actor.getInventory().add(stack))return false;var station=loadedDock();if(station!=null&&Objects.equals(station.rover.rover,getUUID())){station.rover.rover=null;station.setChanged();}discard();return true;}
    @Override public InteractionResult interact(Player actor,InteractionHand hand){
        if(level().isClientSide)return InteractionResult.SUCCESS;var held=actor.getItemInHand(hand);if(actor.isSpectator())return InteractionResult.FAIL;
        if(held.is(ModContent.TELEMETRY_LINKER)&&level() instanceof ServerLevel l){var tag=held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();if(tag.hasUUID("earths_core_channel")&&Objects.equals(channel,tag.getUUID("earths_core_channel"))&&TelemetryData.get(l).grant(channel,actor.getUUID())){for(var p:BlockPos.betweenClosed(blockPosition().offset(-3,-1,-3),blockPosition().offset(3,1,3)))if(l.isLoaded(p)&&l.getBlockEntity(p) instanceof MachineBlockEntity m&&m.kind()==MachineKind.ROVER_DOCK&&m.rover.attach(actor,this))return InteractionResult.SUCCESS;}}
        if(!permitted(actor))return InteractionResult.FAIL;
        if(actor.isShiftKeyDown()&&held.isEmpty())return recover(actor)?InteractionResult.SUCCESS:InteractionResult.FAIL;
        var grade=CasingGrade.of(held);if(grade!=null&&grade!=CasingGrade.LEGACY&&(protection==null||grade.ordinal()>protection.ordinal())){protection=grade;held.shrink(1);return InteractionResult.SUCCESS;}
        if(held.is(ModContent.REPAIR_KIT)&&integrity<100){held.shrink(1);integrity=Math.min(100,integrity+60);return InteractionResult.SUCCESS;}
        if(held.is(Items.WATER_BUCKET)&&coolant.getSpace()>=1000){coolant.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);if(!actor.isCreative())actor.setItemInHand(hand,new ItemStack(Items.BUCKET));return InteractionResult.SUCCESS;}
        if(held.is(submersible()?ModContent.EMPTY_CAN.get():ModContent.CARBIDE_BIT.get())&&inventory.getStackInSlot(0).isEmpty()){inventory.setStackInSlot(0,held.copyWithCount(1));held.shrink(1);return InteractionResult.SUCCESS;}
        actor.displayClientMessage(Component.translatable("message.earths_core.rover_status",Component.translatable("gui.earths_core.rover_state_"+state),energy.getEnergyStored(),coolant.getFluidAmount(),(int)integrity),true);return InteractionResult.SUCCESS;
    }
    @Override public ItemStack getPickResult(){return new ItemStack(vehicleItem());}
    @Override protected void addAdditionalSaveData(CompoundTag t){if(owner!=null)t.putUUID("owner",owner);if(channel!=null)t.putUUID("channel",channel);if(dock!=null)t.putUUID("dock",dock);if(destinationNode!=null)t.putUUID("destinationNode",destinationNode);if(taskId!=null)t.putUUID("taskId",taskId);if(operator!=null)t.putUUID("operator",operator);if(home!=null)t.putLong("home",home.asLong());if(goal!=null)t.putLong("goal",goal.asLong());if(target!=null)t.putLong("target",target.asLong());if(protection!=null)t.putString("protection",protection.name());t.putString("expectedBlock",expectedBlock);t.putInt("state",state);t.putInt("task",task);t.putInt("taskGenerationVersion",taskGenerationVersion);t.putInt("taskDeepCrustVersion",taskDeepCrustVersion);t.putInt("phase",phase);t.putInt("progress",progress);t.putLong("completedTasks",completedTasks);t.putDouble("integrity",integrity);t.putBoolean("phaseLiner",phaseLiner);t.putInt("energy",energy.getEnergyStored());t.put("coolant",coolant.writeToNBT(level().registryAccess(),new CompoundTag()));t.put("inventory",inventory.serializeNBT(level().registryAccess()));var rows=new ListTag();observations.forEach(o->rows.add(o.save()));t.put("observations",rows);}
    @Override protected void readAdditionalSaveData(CompoundTag t){owner=t.hasUUID("owner")?t.getUUID("owner"):null;channel=t.hasUUID("channel")?t.getUUID("channel"):null;dock=t.hasUUID("dock")?t.getUUID("dock"):null;destinationNode=t.hasUUID("destinationNode")?t.getUUID("destinationNode"):null;operator=t.hasUUID("operator")?t.getUUID("operator"):null;taskId=t.hasUUID("taskId")?t.getUUID("taskId"):null;home=t.contains("home")?BlockPos.of(t.getLong("home")):null;goal=t.contains("goal")?BlockPos.of(t.getLong("goal")):null;target=t.contains("target")?BlockPos.of(t.getLong("target")):null;try{protection=CasingGrade.valueOf(t.getString("protection"));}catch(IllegalArgumentException ignored){protection=null;}phaseLiner=t.getBoolean("phaseLiner");expectedBlock=t.getString("expectedBlock");if(expectedBlock.length()>256)expectedBlock="";state=Math.clamp(t.getInt("state"),0,13);task=Math.clamp(t.getInt("task"),0,2);taskGenerationVersion=t.contains("taskGenerationVersion")?t.getInt("taskGenerationVersion"):level() instanceof ServerLevel savedLevel?GeologySavedData.get(savedLevel).generationVersion():1;taskDeepCrustVersion=t.contains("taskDeepCrustVersion")?t.getInt("taskDeepCrustVersion"):1;phase=Math.clamp(t.getInt("phase"),0,4);progress=Math.clamp(t.getInt("progress"),0,5);completedTasks=Math.max(0,t.getLong("completedTasks"));double health=t.contains("integrity")?t.getDouble("integrity"):100;integrity=Double.isFinite(health)?Math.clamp(health,0,100):0;energy.load(t.getInt("energy"));coolant.readFromNBT(level().registryAccess(),t.getCompound("coolant"));if(coolant.getFluid().getFluid()!=Fluids.WATER)coolant.setFluid(FluidStack.EMPTY);inventory.deserializeNBT(level().registryAccess(),t.getCompound("inventory"));observations.clear();for(var value:t.getList("observations",Tag.TAG_COMPOUND)){if(observations.size()>=16)break;DeepObservation.load((CompoundTag)value).ifPresent(observations::add);}path=List.of();serviceIn=0;sync();}
}
