package com.liulichaoxi.earthscore.menu;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.machine.MachineKind;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.player.Player;
import java.util.*;

/** Shared engineering records; all updates are checked against the player's live instrument menu. */
public final class EngineeringArchive {
    public static boolean available(EngineeringMenu menu){return menu.kind().wellhead()||menu.kind()==MachineKind.GEOLOGICAL_TERMINAL||menu.kind()==MachineKind.MISSION_CONTROL||menu.kind()==MachineKind.ENGINEERING_CONSOLE;}
    public static List<GeologySavedData.WellEntry> entries(EngineeringMenu menu){
        var p=menu.machine.getBlockPos();var rows=new ArrayList<>(menu.machine.data().nearbyWells(p.getX(),p.getZ()));
        if(menu.kind().wellhead()&&rows.stream().noneMatch(e->e.well().id.equals(menu.machine.well().id)))rows.addFirst(new GeologySavedData.WellEntry(p.getX(),p.getZ(),menu.machine.well()));
        return rows;
    }
    public static boolean apply(Player player,int containerId,int action,UUID project,String text,int value){
        if(!(player.containerMenu instanceof EngineeringMenu menu)||menu.containerId!=containerId||!available(menu)||!menu.stillValid(player))return false;
        if(action==12){menu.diagnosticsRequested=menu.kind().wellhead();return menu.diagnosticsRequested;}
        if(action==13){menu.productionRequested=menu.kind().wellhead();return menu.productionRequested;}
        if(action==16||action==18){
            menu.diagnosticAction=2;
            if(!(player instanceof net.minecraft.server.level.ServerPlayer)||player.isSpectator()||!player.isAlive()||menu.kind()!=MachineKind.WELLHEAD||!menu.machine.well().id.equals(project)||(action==16?(value<0||value>2):(value!=75&&value!=100&&value!=125)))return false;
            var w=menu.machine.well();if(w.active||w.mode!=WellMode.DRILL)return false;if(action==16)w.projectMode=value;else w.drillLoad=value;menu.machine.data().setDirty();menu.machine.setChanged();menu.diagnosticAction=1;return true;
        }
        if(action==14||action==15||action==17){
            menu.productionAction=2;
            if(!(player instanceof net.minecraft.server.level.ServerPlayer)||player.isSpectator()||!player.isAlive()||!menu.kind().wellhead()||!menu.machine.well().id.equals(project))return false;
            var data=com.liulichaoxi.earthscore.production.ProductionControlData.get(menu.machine.serverLevel());var old=data.setting(project);
            if(action==14&&(value<0||value>100||value%25!=0)||action==15&&(value<0||value>1))return false;
            boolean changed=action==17?data.backPressure(menu.machine,value):data.change(menu.machine,action==14?value:old.valve(),action==15?value==1:old.lift());if(changed)menu.productionAction=1;return changed;
        }
        if(action==9||action==10||action==11){
            menu.diagnosticAction=2;
            if(!(player instanceof net.minecraft.server.level.ServerPlayer)||player.isSpectator()||!player.isAlive()||!menu.kind().wellhead()||!menu.machine.well().id.equals(project))return false;
            var w=menu.machine.well();boolean changed;
            if(action==9){if(w.active&&!w.status.failed())w.status=WellStatus.IDLE;w.active=false;changed=true;}
            else if(action==11){if(w.status.failed()||w.sealed||w.integrity<=0)return false;w.active=true;changed=true;}
            else changed=menu.machine.handleButton(player,5);
            if(changed){w.recordStatus(player.level().getGameTime());menu.machine.data().setDirty();menu.machine.setChanged();}
            if(changed)menu.diagnosticAction=1;return changed;
        }
        if(action>=4)return com.liulichaoxi.earthscore.research.ScientificProjects.apply(player,menu,action,project,text,value);
        var row=entries(menu).stream().filter(e->e.well().id.equals(project)).findFirst();if(row.isEmpty())return false;
        var w=row.get().well();
        switch(action){
            case 1 -> w.name(text);
            case 2 -> {if(value<0||value>6371000)return false;w.targetDepth=value;}
            case 3 -> {if(w.active)return false;w.sealed=!w.sealed;w.status=w.sealed?WellStatus.SEALED:WellStatus.IDLE;}
            default -> {return false;}
        }
        w.recordStatus(player.level().getGameTime());menu.machine.data().setDirty();return true;
    }
    public static CompoundTag snapshot(EngineeringMenu menu,int cx,int cz){
        return snapshot(menu,cx,cz,new UUID(0,0));
    }
    public static CompoundTag snapshot(EngineeringMenu menu,int cx,int cz,UUID selected){
        var p=menu.machine.getBlockPos();int originX=Math.floorDiv(p.getX(),128),originZ=Math.floorDiv(p.getZ(),128);
        cx=Math.clamp(cx,originX-256,originX+256);cz=Math.clamp(cz,originZ-256,originZ+256);
        var tag=new CompoundTag();tag.putInt("centerX",cx);tag.putInt("centerZ",cz);tag.putInt("generationVersion",menu.machine.data().generationVersion());ListTag cells=new ListTag();
        for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++)cells.add(menu.machine.data().evidenceCell(cx+x,cz+z));tag.put("cells",cells);
        var rows=entries(menu);UUID detailId=rows.stream().anyMatch(e->e.well().id.equals(selected))?selected:rows.isEmpty()?new UUID(0,0):rows.getFirst().well().id;
        ListTag projects=new ListTag();for(var row:rows){
            var w=row.well();var v=w.save();v.putInt("x",row.x());v.putInt("z",row.z());
            v.putInt("sectionCount",w.sections.size());v.putBoolean("sectionDetailsLoaded",w.id.equals(detailId));if(!w.id.equals(detailId))v.remove("sections");
            var column=menu.machine.data().column(menu.machine.serverLevel().getSeed(),row.x(),row.z());v.put("budget",EngineeringBudget.estimate(w,column));
            var blueprint=RigBlueprints.get(w.blueprint);v.putString("blueprintName",blueprint==null?w.blueprint:blueprint.name());
            v.putInt("confidence",menu.machine.data().confidence(row.x(),row.z()));
            v.put("assessment",com.liulichaoxi.earthscore.research.ProjectAssessment.assess(menu.machine.data(),row.x(),row.z(),w));
            if(w.id.equals(detailId)){var evidence=new ListTag();menu.machine.data().evidence(row.x(),row.z()).forEach(e->evidence.add(e.save()));v.put("surveyEvidence",evidence);}
            menu.machine.data().observation(row.x(),row.z()).ifPresent(o->v.put("observation",o.save()));projects.add(v);
        }tag.put("projects",projects);if(menu.kind()==MachineKind.MISSION_CONTROL)tag.put("telemetry",com.liulichaoxi.earthscore.telemetry.TelemetryData.get(menu.machine.serverLevel()).snapshot(menu.machine.telemetry.channel));
        if(menu.kind().wellhead()&&menu.diagnosticsRequested){var diagnostics=WellDiagnostics.snapshot(menu.machine);diagnostics.putInt("actionResult",menu.diagnosticAction);tag.put("diagnostics",diagnostics);}
        if(menu.kind().wellhead()&&menu.productionRequested){var production=com.liulichaoxi.earthscore.production.ProductionOperation.snapshot(menu.machine);production.putInt("actionResult",menu.productionAction);tag.put("production",production);}
        if(menu.viewer instanceof net.minecraft.server.level.ServerPlayer player){tag.put("science",com.liulichaoxi.earthscore.research.ScientificData.get(menu.machine.serverLevel()).snapshot(player,p,menu.scienceSelection));tag.putInt("scienceAction",menu.scienceAction);}return tag;
    }
    private EngineeringArchive(){}
}
