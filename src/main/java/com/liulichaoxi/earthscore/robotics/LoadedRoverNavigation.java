package com.liulichaoxi.earthscore.robotics;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Local ground navigation inspects actual loaded collision space, never tunnels or loads unknown terrain. */
public final class LoadedRoverNavigation {
    public static final int RANGE=48,MAX_VISITED=4096;
    public record Route(List<BlockPos> cells,int reason){public boolean found(){return reason==0&&!cells.isEmpty();}}
    public static boolean loaded(ServerLevel level,BlockPos feet){return level.isLoaded(feet)&&level.isLoaded(feet.above())&&level.isLoaded(feet.below());}
    public static boolean ground(ServerLevel level,BlockPos feet){
        if(!loaded(level,feet)||feet.getY()<level.getMinBuildHeight()+1||feet.getY()>=level.getMaxBuildHeight()-1||!level.getWorldBorder().isWithinBounds(feet))return false;
        if(!level.getFluidState(feet).isEmpty()||!level.getFluidState(feet.below()).isEmpty())return false;
        if(!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP))return false;
        // Plan against blocks; actual Entity.move handles temporary vehicle/player collisions.
        return level.noBlockCollision(null,new AABB(feet.getX()+.05,feet.getY()+.01,feet.getZ()+.05,feet.getX()+.95,feet.getY()+.86,feet.getZ()+.95));
    }
    /** The real body can be supported by its front track while its center is between stair cells. */
    public static boolean supported(ServerLevel level,net.minecraft.world.entity.Entity entity){
        var b=entity.getBoundingBox();if(b.minY<level.getMinBuildHeight()+1||b.maxY>=level.getMaxBuildHeight()||!level.getWorldBorder().isWithinBounds(b))return false;
        for(var p:BlockPos.betweenClosed(BlockPos.containing(b.minX+.001,b.minY-.03,b.minZ+.001),BlockPos.containing(b.maxX-.001,b.maxY-.001,b.maxZ-.001)))if(!level.isLoaded(p)||!level.getFluidState(p).isEmpty())return false;
        if(!level.noBlockCollision(entity,b.deflate(.001)))return false;
        var sole=new AABB(b.minX+.001,b.minY-.03,b.minZ+.001,b.maxX-.001,b.minY+.001,b.maxZ-.001);
        return !level.noBlockCollision(entity,sole);
    }
    public static Route route(ServerLevel level,BlockPos start,BlockPos goal){
        if(Math.abs(start.getX()-goal.getX())>RANGE||Math.abs(start.getZ()-goal.getZ())>RANGE||Math.abs(start.getY()-goal.getY())>8)return new Route(List.of(),4);
        if(!loaded(level,goal))return new Route(List.of(),10);if(!ground(level,goal))return new Route(List.of(),4);
        Map<BlockPos,BlockPos> previous=new HashMap<>();ArrayDeque<BlockPos> queue=new ArrayDeque<>();previous.put(start.immutable(),null);queue.add(start.immutable());boolean unloaded=false;
        while(!queue.isEmpty()&&previous.size()<MAX_VISITED){var p=queue.removeFirst();if(p.equals(goal)){List<BlockPos> path=new ArrayList<>();for(var q=p;q!=null;q=previous.get(q))path.add(q);Collections.reverse(path);return new Route(List.copyOf(path),0);}
            for(var direction:Direction.Plane.HORIZONTAL)for(int dy:new int[]{0,1,-1}){
                var q=p.relative(direction).above(dy);if(Math.abs(q.getX()-start.getX())>RANGE||Math.abs(q.getZ()-start.getZ())>RANGE||Math.abs(q.getY()-start.getY())>8||previous.containsKey(q))continue;
                if(!loaded(level,q)){unloaded=true;continue;}if(!ground(level,q))continue;
                if(dy>0&&!level.noBlockCollision(null,new AABB(p.getX()+.05,p.getY()+1.01,p.getZ()+.05,p.getX()+.95,p.getY()+1.86,p.getZ()+.95)))continue;
                previous.put(q.immutable(),p);queue.add(q.immutable());break;
            }
        }
        return new Route(List.of(),unloaded?10:4);
    }
    private LoadedRoverNavigation(){}
}
