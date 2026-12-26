package com.liulichaoxi.earthscore.robotics;

import com.liulichaoxi.earthscore.drilling.CasingGrade;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;

/** Explicit local operations; a missing or unloaded vehicle is never replaced with a duplicate. */
public final class RoverDockRuntime {
    private final MachineBlockEntity host;public UUID rover;public int state;
    private java.lang.ref.WeakReference<PressureRoverEntity> justAttached=new java.lang.ref.WeakReference<>(null);
    public RoverDockRuntime(MachineBlockEntity host){this.host=host;}
    public BlockPos pad(){return host.getBlockPos().relative(host.getBlockState().getValue(MachineBlock.FACING));}
    public PressureRoverEntity current(){
        if(rover==null)return null;
        var entity=host.serverLevel().getEntity(rover);var r=entity instanceof PressureRoverEntity tracked?tracked:justAttached.get();
        // A freshly accepted entity may not enter Minecraft's visible UUID lookup until the next chunk update.
        // This weak reference holds only the actual entity just attached here, and expires on removal/unload.
        return r!=null&&!r.isRemoved()&&r.level()==host.getLevel()&&rover.equals(r.getUUID())&&host.serverLevel().isLoaded(r.blockPosition())&&Objects.equals(r.dock,host.telemetry.node)&&Objects.equals(r.channel,host.telemetry.channel)?r:null;
    }
    private boolean permitted(Player actor){return !actor.isSpectator()&&host.telemetry.channel!=null&&host.telemetry.data().permitted(host.telemetry.channel,actor.getUUID());}
    public boolean attach(Player actor,PressureRoverEntity r){
        if(!permitted(actor)||!r.permitted(actor)||r.level()!=host.getLevel()||!Objects.equals(r.channel,host.telemetry.channel)||r.distanceToSqr(pad().getX()+.5,pad().getY(),pad().getZ()+.5)>9||rover!=null&&!rover.equals(r.getUUID())||!(r.submersible()?LoadedCoreNavigation.cell(host.serverLevel(),pad(),pad()):LoadedRoverNavigation.ground(host.serverLevel(),pad())))return false;
        if(r.home!=null)for(var direction:Direction.Plane.HORIZONTAL)if(!host.serverLevel().isLoaded(r.home.relative(direction))){state=PressureRoverEntity.UNLOADED;return false;}
        var old=r.loadedDock();if(old!=null&&old!=host&&Objects.equals(old.rover.rover,r.getUUID())){old.rover.rover=null;old.setChanged();}
        rover=r.getUUID();justAttached=new java.lang.ref.WeakReference<>(r);r.home=pad();r.dock=host.telemetry.node;r.channel=host.telemetry.channel;if(r.phase!=0)r.returnHome(actor);host.setChanged();return true;
    }
    public void tick(){
        var r=current();if(r==null){state=rover==null?0:PressureRoverEntity.UNLOADED;return;}state=r.state;
        if(!host.enabled()||!com.liulichaoxi.earthscore.telemetry.TelemetryNetwork.powered(host)||r.home==null||r.distanceToSqr(r.home.getX()+.5,r.home.getY(),r.home.getZ()+.5)>2.25)return;
        for(var observation:r.observations)if(host.telemetry.observations.stream().noneMatch(o->o.id().equals(observation.id()))){host.telemetry.observations.add(observation);while(host.telemetry.observations.size()>16)host.telemetry.observations.removeFirst();}r.observations.clear();
        int power=r.energy.receiveEnergy(Math.min(1600,host.energy.getEnergyStored()),true);host.energy.consume(power);r.energy.receiveEnergy(power,false);
        if(host.tank.getFluid().getFluid()==Fluids.WATER){int amount=r.coolant.fill(new FluidStack(Fluids.WATER,Math.min(200,host.tank.getFluidAmount())),FluidAction.SIMULATE);if(amount>0){host.tank.drain(amount,FluidAction.EXECUTE);r.coolant.fill(new FluidStack(Fluids.WATER,amount),FluidAction.EXECUTE);}}
        var input=host.inventory.getStackInSlot(0);if(input.is(r.submersible()?ModContent.EMPTY_CAN.get():ModContent.CARBIDE_BIT.get())&&r.inventory.getStackInSlot(0).isEmpty()){r.inventory.setStackInSlot(0,input.copyWithCount(1));host.inventory.extractItem(0,1,false);}host.setChanged();
    }
    public boolean button(Player actor,int id){
        if(!permitted(actor))return false;var r=current();
        if(id==40){
            var input=host.inventory.getStackInSlot(0);boolean liquid=input.is(ModContent.CORE_SUBMERSIBLE);
            if(rover!=null||!host.enabled()||!com.liulichaoxi.earthscore.telemetry.TelemetryNetwork.powered(host)||!liquid&&!input.is(ModContent.PRESSURE_ROVER))return false;
            if(!(liquid?LoadedCoreNavigation.cell(host.serverLevel(),pad(),pad()):LoadedRoverNavigation.ground(host.serverLevel(),pad()))){state=PressureRoverEntity.BLOCKED;return false;}
            var candidate=(liquid?ModRovers.SUBMERSIBLE:ModRovers.ROVER).get().create(host.serverLevel());if(candidate==null)return false;var data=PressureRoverItem.contents(input);
            if(!data.isEmpty()){if(liquid?!data.getString("vehicleKind").equals("core_submersible"):data.contains("vehicleKind")){state=PressureRoverEntity.INVALID_TARGET;return false;}candidate.unpack(data);}
            if(candidate.phase!=0||candidate.owner!=null&&!candidate.permitted(actor)){state=PressureRoverEntity.NO_OPERATOR;return false;}
            if(host.serverLevel().getEntity(candidate.getUUID())!=null){state=PressureRoverEntity.BLOCKED;return false;}candidate.owner=candidate.owner==null?actor.getUUID():candidate.owner;candidate.channel=host.telemetry.channel;candidate.dock=host.telemetry.node;candidate.home=pad();candidate.stop();candidate.setPos(pad().getX()+.5,pad().getY(),pad().getZ()+.5);
            var grade=CasingGrade.of(host.inventory.getStackInSlot(1));boolean upgraded=grade!=null&&grade!=CasingGrade.LEGACY&&(candidate.protection==null||grade.ordinal()>candidate.protection.ordinal());if(upgraded)candidate.protection=grade;
            if(!candidate.ratingSafe(pad())){state=PressureRoverEntity.UNSAFE;return false;}if(!host.serverLevel().noCollision(candidate,candidate.getBoundingBox())||!host.serverLevel().addFreshEntity(candidate))return false;rover=candidate.getUUID();justAttached=new java.lang.ref.WeakReference<>(candidate);host.inventory.extractItem(0,1,false);if(upgraded)host.inventory.extractItem(1,1,false);host.setChanged();return true;
        }
        if(r==null)return false;
        if(id==41){
            var card=host.inventory.getStackInSlot(1);var route=RoverRouteCardItem.route(card);if(!card.is(ModContent.ROVER_ROUTE_CARD)||!route.contains("target")||!route.contains("stand")||!route.getString("dimension").equals(host.serverLevel().dimension().location().toString())||r.phase!=0)return false;
            var target=BlockPos.of(route.getLong("target"));var stand=BlockPos.of(route.getLong("stand"));if(Math.abs(target.getX()-pad().getX())>48||Math.abs(target.getZ()-pad().getZ())>48||Math.abs(target.getY()-pad().getY())>(r.submersible()?16:8))return false;
            if(r.submersible()!=route.getBoolean("liquid"))return false;
            int mode=route.getInt("mode");if(mode==2){if(!host.serverLevel().isLoaded(target)||!(host.serverLevel().getBlockEntity(target) instanceof MachineBlockEntity d)||d==host||d.kind()!=MachineKind.ROVER_DOCK||!Objects.equals(d.telemetry.channel,host.telemetry.channel)||!route.hasUUID("destinationNode")||!route.getUUID("destinationNode").equals(d.telemetry.node))return false;if(!r.cargo().isEmpty())return false;boolean goods=false;for(int i=2;i<6;i++)if(!host.inventory.getStackInSlot(i).isEmpty()){goods=true;int slot=i-1;if(!r.inventory.getStackInSlot(slot).isEmpty())return false;}if(!goods)return false;}
            if(mode!=1&&mode!=2||!r.begin(actor,mode,target,stand,route.getString("block"),route.hasUUID("destinationNode")?route.getUUID("destinationNode"):null))return false;
            if(mode==2)for(int i=2;i<6;i++)r.inventory.setStackInSlot(i-1,host.inventory.extractItem(i,64,false));host.setChanged();return true;
        }
        if(id==42)return r.returnHome(actor);
        if(id==43){if(r.phase!=0||r.goal!=null||r.home==null||r.distanceToSqr(r.home.getX()+.5,r.home.getY(),r.home.getZ()+.5)>2.25)return false;var packed=r.packed();if(!host.canAcceptOutputs(packed)){state=PressureRoverEntity.OUTPUT_FULL;return false;}host.addOutput(packed);r.discard();rover=null;host.setChanged();return true;}
        if(id==44){var grade=CasingGrade.of(host.inventory.getStackInSlot(1));if(grade==null||grade==CasingGrade.LEGACY||r.protection!=null&&r.protection.ordinal()>=grade.ordinal())return false;r.protection=grade;host.inventory.extractItem(1,1,false);host.setChanged();return true;}
        if(id==46){
            if(r.phaseLiner||r.phase!=0||r.goal!=null||r.home==null||r.distanceToSqr(r.home.getX()+.5,r.home.getY(),r.home.getZ()+.5)>2.25||!host.enabled()||!com.liulichaoxi.earthscore.telemetry.TelemetryNetwork.powered(host)||!host.inventory.getStackInSlot(0).is(ModContent.PHASE_INSULATION_LINER)||host.energy.getEnergyStored()<MachineBlockEntity.powerCost(500))return false;
            host.energy.consume(MachineBlockEntity.powerCost(500));host.inventory.extractItem(0,1,false);r.phaseLiner=true;host.setChanged();return true;
        }
        if(id==45){if(r.integrity>=100||!host.inventory.getStackInSlot(0).is(ModContent.REPAIR_KIT))return false;r.integrity=Math.min(100,r.integrity+60);host.inventory.extractItem(0,1,false);host.setChanged();return true;}
        return false;
    }
    public CompoundTag save(){var t=new CompoundTag();if(rover!=null)t.putUUID("rover",rover);t.putInt("state",state);return t;}
    public void load(CompoundTag t){rover=t.hasUUID("rover")?t.getUUID("rover"):null;state=Math.clamp(t.getInt("state"),0,13);}
}
