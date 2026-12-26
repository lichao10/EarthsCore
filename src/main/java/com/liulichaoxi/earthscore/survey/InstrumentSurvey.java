package com.liulichaoxi.earthscore.survey;

import com.liulichaoxi.earthscore.machine.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Paid acquisition state, saved with the instrument; incomplete scans produce no evidence. */
public final class InstrumentSurvey {
    private final MachineBlockEntity owner;
    public int profile,elapsed,state,interference;
    public boolean active;
    private UUID acquisition=UUID.randomUUID();
    private SurveyEvidence last;
    public InstrumentSurvey(MachineBlockEntity owner){this.owner=owner;}
    public SurveyMethod method(){return SurveyMethod.forMachine(owner.kind());}
    public int duration(){return profile==0?6:12;}
    public int sampleCount(){int n=profile==0?3:5;return n*n;}
    public int stepEnergy(){return MachineBlockEntity.powerCost(method().stepEnergy(profile));}
    public SurveyEvidence last(){return last;}
    private boolean stableBase(){var level=owner.serverLevel();var p=owner.getBlockPos().below();return level.getFluidState(p).isEmpty()&&!level.getBlockState(p).getCollisionShape(level,p).isEmpty();}
    public boolean button(Player player,int id){
        if(id==21){if(active)return false;profile=1-profile;owner.setChanged();return true;}
        if(id!=0)return false;
        if(active){active=false;elapsed=0;state=0;owner.setChanged();return true;}
        if(!owner.serverLevel().dimension().equals(Level.OVERWORLD)){state=5;player.displayClientMessage(Component.translatable("message.earths_core.surface_survey_only"),true);return false;}
        if(!stableBase()){state=3;player.displayClientMessage(Component.translatable("message.earths_core.survey_foundation"),true);return false;}
        if(owner.energy.getEnergyStored()<stepEnergy()){state=2;return false;}
        active=true;elapsed=0;state=1;acquisition=UUID.randomUUID();owner.setChanged();return true;
    }
    public void tick(){
        if(!active||!owner.enabled())return;
        if(!stableBase()){state=3;return;}
        if(owner.energy.getEnergyStored()<stepEnergy()){state=2;return;}
        state=1;interference=interference();owner.energy.consume(stepEnergy());owner.recordGeneration(1);
        if(++elapsed<duration())return;
        var pos=owner.getBlockPos();var samples=GeophysicalSignals.acquire(owner.data(),owner.serverLevel().getSeed(),pos,owner.kind().id(),method(),profile,interference,owner.serverLevel().getGameTime(),acquisition);
        samples.forEach(owner.data()::recordEvidence);int cx=Math.floorDiv(pos.getX(),128),cz=Math.floorDiv(pos.getZ(),128);last=samples.stream().filter(e->e.cellX()==cx&&e.cellZ()==cz).findFirst().orElseThrow();active=false;state=4;owner.setChanged();
    }
    private int interference(){
        int count=0;var level=owner.serverLevel();var center=owner.getBlockPos();
        for(BlockPos p:BlockPos.betweenClosed(center.offset(-3,-1,-3),center.offset(3,2,3))){
            if(p.equals(center)||!level.isLoaded(p))continue;var state=level.getBlockState(p);
            if(method()!=SurveyMethod.GRAVITY&&(state.is(Blocks.IRON_BLOCK)||state.is(Blocks.ANVIL)||state.is(Blocks.CHIPPED_ANVIL)||state.is(Blocks.DAMAGED_ANVIL)))count+=3;
            if(level.getBlockEntity(p)instanceof MachineBlockEntity m&&m.getBlockState().getValue(MachineBlock.ACTIVE)&&(!m.kind().surveyInstrument()||m!=owner))count+=method()==SurveyMethod.GRAVITY?2:4;
        }
        return Math.clamp(count,0,30);
    }
    public CompoundTag save(){var t=new CompoundTag();t.putInt("profile",profile);t.putInt("elapsed",elapsed);t.putInt("state",state);t.putInt("interference",interference);t.putBoolean("active",active);t.putUUID("acquisition",acquisition);if(last!=null)t.put("last",last.save());return t;}
    public void load(CompoundTag t){profile=Math.clamp(t.getInt("profile"),0,1);elapsed=Math.clamp(t.getInt("elapsed"),0,duration());state=Math.clamp(t.getInt("state"),0,5);interference=Math.clamp(t.getInt("interference"),0,30);active=t.getBoolean("active")&&elapsed<duration();if(t.hasUUID("acquisition"))acquisition=t.getUUID("acquisition");last=SurveyEvidence.load(t.getCompound("last")).filter(e->e.method()==method()).orElse(null);}
}
