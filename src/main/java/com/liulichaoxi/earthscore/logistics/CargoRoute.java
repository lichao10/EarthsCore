package com.liulichaoxi.earthscore.logistics;

import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.telemetry.*;
import com.liulichaoxi.earthscore.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** One physical adjacent boundary, with loaded checks before any block inspection. */
public final class CargoRoute {
    public static MachineBlockEntity loaded(MinecraftServer server,ResourceLocation dimension,BlockPos pos,UUID node,UUID channel){
        var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));
        if(level==null||!level.isLoaded(pos))return null;
        return level.getBlockEntity(pos) instanceof MachineBlockEntity m&&m.kind()==MachineKind.DEEP_CARGO_PORT&&m.telemetry.node.equals(node)&&Objects.equals(m.telemetry.channel,channel)?m:null;
    }
    public static boolean isLoaded(MinecraftServer server,ResourceLocation dimension,BlockPos pos){var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));return level!=null&&level.isLoaded(pos);}
    /** -1 means the boundary could not be inspected without loading unknown chunks. */
    public static int boundary(ServerLevel level,BlockPos pos){
        if(!level.getWorldBorder().isWithinBounds(pos))return 0;
        for(int dx:new int[]{-2,0,2})for(int dz:new int[]{-2,0,2})if(!level.isLoaded(pos.offset(dx,0,dz)))return -1;
        return DeepRealms.boundary(level,pos);
    }
    private static boolean geometry(ResourceLocation first,BlockPos a,ResourceLocation second,BlockPos b){
        var upper=DeepLayer.at(ResourceKey.create(Registries.DIMENSION,first));var lower=DeepLayer.at(ResourceKey.create(Registries.DIMENSION,second));
        return upper!=null&&lower!=null&&Math.abs(upper.order()-lower.order())==1&&Math.abs((long)a.getX()-b.getX())<=4&&Math.abs((long)a.getZ()-b.getZ())<=4;
    }
    public static int reason(MachineBlockEntity source,TelemetryData.Node destination){
        if(destination==null)return CargoJob.NO_DESTINATION;
        if(source.kind()!=MachineKind.DEEP_CARGO_PORT||destination.kind()!=MachineKind.DEEP_CARGO_PORT||!Objects.equals(source.telemetry.channel,destination.channel()))return CargoJob.DESTINATION_CHANGED;
        if(!geometry(source.serverLevel().dimension().location(),source.getBlockPos(),destination.dimension(),destination.pos()))return CargoJob.BOUNDARY;
        var server=source.serverLevel().getServer();if(!isLoaded(server,destination.dimension(),destination.pos()))return CargoJob.UNLOADED;
        var actual=loaded(server,destination.dimension(),destination.pos(),destination.id(),destination.channel());return actual==null?CargoJob.DESTINATION_CHANGED:reason(source,actual);
    }
    public static boolean valid(MachineBlockEntity source,MachineBlockEntity destination){return reason(source,destination)==CargoJob.IDLE;}
    public static int reason(MachineBlockEntity source,MachineBlockEntity destination){
        if(source==null||destination==null)return CargoJob.UNLOADED;
        if(source.kind()!=MachineKind.DEEP_CARGO_PORT||destination.kind()!=MachineKind.DEEP_CARGO_PORT||source.telemetry.channel==null||!Objects.equals(source.telemetry.channel,destination.telemetry.channel))return CargoJob.DESTINATION_CHANGED;
        var a=source.serverLevel();var b=destination.serverLevel();var pa=source.getBlockPos();var pb=destination.getBlockPos();
        if(!geometry(a.dimension().location(),pa,b.dimension().location(),pb)||!a.getWorldBorder().isWithinBounds(pa)||!b.getWorldBorder().isWithinBounds(pb))return CargoJob.BOUNDARY;
        int ea=boundary(a,pa),eb=boundary(b,pb);if(ea<0||eb<0)return CargoJob.UNLOADED;
        var first=DeepLayer.at(a.dimension());var second=DeepLayer.at(b.dimension());boolean sourceUpper=first.order()<second.order();int upperEdge=sourceUpper?ea:eb,lowerEdge=sourceUpper?eb:ea;
        if((upperEdge!=2&&upperEdge!=3)||lowerEdge!=1)return CargoJob.BOUNDARY;
        var upper=sourceUpper?source:destination;
        if(DeepLayer.at(upper.serverLevel().dimension())==DeepLayer.SURFACE){
            var data=GeologySavedData.get(upper.serverLevel());var at=upper.getBlockPos();
            boolean reached=data.nearbyWells(at.getX(),at.getZ()).stream().anyMatch(row->Math.abs((long)row.x()-at.getX())<=8&&Math.abs((long)row.z()-at.getZ())<=8&&!row.well().sealed&&!row.well().status.failed()&&row.well().depth>=data.column(upper.serverLevel().getSeed(),row.x(),row.z()).province().mohoDepthMetres());
            if(!reached)return CargoJob.BOUNDARY;
        }
        return CargoJob.IDLE;
    }
    public static List<TelemetryData.Node> candidates(MachineBlockEntity source){
        if(source.telemetry.channel==null)return List.of();
        return TelemetryData.get(source.serverLevel()).nodes(source.telemetry.channel).stream().filter(n->!n.id().equals(source.telemetry.node)&&n.kind()==MachineKind.DEEP_CARGO_PORT&&reason(source,n)==CargoJob.IDLE)
            .sorted(Comparator.comparing((TelemetryData.Node n)->n.dimension().toString()).thenComparingInt(n->n.pos().getX()).thenComparingInt(n->n.pos().getZ()).thenComparingInt(n->n.pos().getY()).thenComparing(n->n.id().toString())).toList();
    }
    private CargoRoute(){}
}
