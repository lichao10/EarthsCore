package com.liulichaoxi.earthscore.robotics;

import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.registry.ModFluids;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Six-axis local travel through real core melt. Only the exact home pad may be dry. */
public final class LoadedCoreNavigation {
    public static boolean melt(net.minecraft.world.level.material.FluidState fluid){return !fluid.isEmpty()&&fluid.getFluidType()==ModFluids.fluid(FluidKind.CORE_MELT).getFluidType();}
    public static boolean cell(ServerLevel level,BlockPos p,BlockPos home){
        if(!LoadedRoverNavigation.loaded(level,p)||p.getY()<level.getMinBuildHeight()+1||p.getY()>=level.getMaxBuildHeight()-1||!level.getWorldBorder().isWithinBounds(p))return false;
        if(!level.noBlockCollision(null,new AABB(p.getX()+.06,p.getY()+.01,p.getZ()+.06,p.getX()+.94,p.getY()+.84,p.getZ()+.94)))return false;
        return melt(level.getFluidState(p))||p.equals(home)&&level.getFluidState(p).isEmpty();
    }
    public static boolean body(ServerLevel level,Entity entity,BlockPos home){
        var box=entity.getBoundingBox();if(!level.getWorldBorder().isWithinBounds(box)||!level.noBlockCollision(entity,box.deflate(.001)))return false;
        for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX+.001,box.minY+.001,box.minZ+.001),BlockPos.containing(box.maxX-.001,box.maxY-.001,box.maxZ-.001)))
            if(!level.isLoaded(p)||!melt(level.getFluidState(p))&&!(p.equals(home)&&level.getFluidState(p).isEmpty()))return false;
        return true;
    }
    public static LoadedRoverNavigation.Route route(ServerLevel level,BlockPos start,BlockPos goal,BlockPos home){
        if(Math.abs(start.getX()-goal.getX())>48||Math.abs(start.getZ()-goal.getZ())>48||Math.abs(start.getY()-goal.getY())>16)return new LoadedRoverNavigation.Route(List.of(),4);
        if(!LoadedRoverNavigation.loaded(level,goal))return new LoadedRoverNavigation.Route(List.of(),10);
        if(!cell(level,start,home)||!cell(level,goal,home))return new LoadedRoverNavigation.Route(List.of(),4);
        var previous=new HashMap<BlockPos,BlockPos>();var queue=new ArrayDeque<BlockPos>();previous.put(start.immutable(),null);queue.add(start.immutable());boolean unloaded=false;
        while(!queue.isEmpty()&&previous.size()<4096){var p=queue.removeFirst();if(p.equals(goal)){var cells=new ArrayList<BlockPos>();for(var q=p;q!=null;q=previous.get(q))cells.add(q);Collections.reverse(cells);return new LoadedRoverNavigation.Route(List.copyOf(cells),0);}
            for(var direction:Direction.values()){var q=p.relative(direction);if(previous.containsKey(q)||Math.abs(q.getX()-start.getX())>48||Math.abs(q.getZ()-start.getZ())>48||Math.abs(q.getY()-start.getY())>16)continue;
                if(!LoadedRoverNavigation.loaded(level,q)){unloaded=true;continue;}if(!cell(level,q,home))continue;previous.put(q.immutable(),p);queue.add(q.immutable());}
        }
        return new LoadedRoverNavigation.Route(List.of(),unloaded?10:4);
    }
    private LoadedCoreNavigation(){}
}
