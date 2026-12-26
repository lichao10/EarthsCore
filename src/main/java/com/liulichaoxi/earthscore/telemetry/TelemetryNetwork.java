package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.world.DeepLayer;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import java.util.*;

/** FE cables carry a future wired data link. No radio through the Earth's core and no forced chunks. */
public final class TelemetryNetwork {
    public static MachineBlockEntity loaded(net.minecraft.server.MinecraftServer server,TelemetryData.Node node){var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,node.dimension()));if(level==null||!level.isLoaded(node.pos()))return null;return level.getBlockEntity(node.pos()) instanceof MachineBlockEntity m&&m.kind()==node.kind()&&m.telemetry.node.equals(node.id())&&Objects.equals(m.telemetry.channel,node.channel())?m:null;}
    public static boolean powered(MachineBlockEntity m){return m.enabled()&&m.telemetry.integrity>=50&&m.telemetry.poweredUntil>=m.serverLevel().getServer().overworld().getGameTime()&&m.telemetry.ratingSafe();}
    public static boolean connected(MachineBlockEntity a,MachineBlockEntity b){
        if(a.serverLevel()!=b.serverLevel())return boundary(a,b);
        if(a.getBlockPos().distManhattan(b.getBlockPos())==1)return true;
        var level=a.serverLevel();Set<BlockPos> visited=new HashSet<>();ArrayDeque<BlockPos> queue=new ArrayDeque<>();queue.add(a.getBlockPos());visited.add(a.getBlockPos());
        while(!queue.isEmpty()&&visited.size()<=512){var p=queue.removeFirst();for(var side:Direction.values()){var next=p.relative(side);if(!level.isLoaded(next))continue;if(next.equals(b.getBlockPos()))return true;if(visited.contains(next))continue;if(level.getBlockEntity(next) instanceof MachineBlockEntity cable&&(cable.kind()==MachineKind.FE_CABLE||cable.kind()==MachineKind.PRESSURE_FEEDTHROUGH)){visited.add(next.immutable());queue.add(next.immutable());}}}return false;
    }
    private static boolean boundary(MachineBlockEntity a,MachineBlockEntity b){
        if(a.kind()!=MachineKind.DEEP_RELAY||b.kind()!=MachineKind.DEEP_RELAY)return false;var first=DeepLayer.at(a.serverLevel().dimension());var second=DeepLayer.at(b.serverLevel().dimension());if(first==null||second==null||Math.abs(first.order()-second.order())!=1)return false;
        var upper=first.order()<second.order()?a:b;var lower=upper==a?b:a;var upperLayer=DeepLayer.at(upper.serverLevel().dimension());
        if(upper.getBlockPos().getY()>upper.serverLevel().getMinBuildHeight()+7||lower.getBlockPos().getY()<lower.serverLevel().getMaxBuildHeight()-8||Math.abs(upper.getBlockPos().getX()-lower.getBlockPos().getX())>4||Math.abs(upper.getBlockPos().getZ()-lower.getBlockPos().getZ())>4)return false;
        if(upperLayer==DeepLayer.SURFACE){var data=GeologySavedData.get(upper.serverLevel());return data.nearbyWells(upper.getBlockPos().getX(),upper.getBlockPos().getZ()).stream().anyMatch(row->Math.abs(row.x()-upper.getBlockPos().getX())<=8&&Math.abs(row.z()-upper.getBlockPos().getZ())<=8&&!row.well().sealed&&!row.well().status.failed()&&row.well().depth>=data.column(upper.serverLevel().getSeed(),row.x(),row.z()).province().mohoDepthMetres());}return true;
    }
    public static Optional<List<MachineBlockEntity>> path(MachineBlockEntity source,MachineKind targetKind){
        if(source.telemetry.channel==null||!powered(source))return Optional.empty();var data=TelemetryData.get(source.serverLevel());var server=source.serverLevel().getServer();var devices=new ArrayList<MachineBlockEntity>();for(var node:data.nodes(source.telemetry.channel)){var m=loaded(server,node);if(m!=null&&powered(m))devices.add(m);}if(devices.stream().noneMatch(m->m==source))devices.add(source);
        var queue=new ArrayDeque<MachineBlockEntity>();var predecessor=new IdentityHashMap<MachineBlockEntity,MachineBlockEntity>();queue.add(source);predecessor.put(source,null);
        while(!queue.isEmpty()){var next=queue.removeFirst();if(next!=source&&next.kind()==targetKind&&next.serverLevel().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)){var route=new ArrayList<MachineBlockEntity>();for(var m=next;m!=null;m=predecessor.get(m))route.add(m);Collections.reverse(route);return Optional.of(List.copyOf(route));}for(var other:devices)if(!predecessor.containsKey(other)&&connected(next,other)){predecessor.put(other,next);queue.add(other);}}return Optional.empty();
    }
    private TelemetryNetwork(){}
}
