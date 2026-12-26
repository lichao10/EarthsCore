package com.liulichaoxi.earthscore.world;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.research.Discovery;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import java.util.List;

/** Saved destination IDs are stable; physical ordering is independent of them. */
public enum DeepLayer {
    SURFACE(0,"surface",0,0,null),
    MANTLE(1,"mantle",0,EarthProfile.LOWER_MANTLE_TOP,Discovery.MANTLE),
    OUTER_CORE(2,"outer_core",EarthProfile.OUTER_CORE_TOP,EarthProfile.INNER_CORE_TOP,Discovery.OUTER_CORE),
    INNER_CORE(3,"inner_core",EarthProfile.INNER_CORE_TOP,EarthProfile.RADIUS,Discovery.INNER_CORE),
    LOWER_MANTLE(4,"lower_mantle",EarthProfile.LOWER_MANTLE_TOP,EarthProfile.OUTER_CORE_TOP,Discovery.LOWER_MANTLE);
    public static final List<DeepLayer> ORDER=List.of(SURFACE,MANTLE,LOWER_MANTLE,OUTER_CORE,INNER_CORE);
    private final int savedId,top,bottom;
    private final String name;
    private final Discovery required;
    DeepLayer(int id,String name,int top,int bottom,Discovery required){savedId=id;this.name=name;this.top=top;this.bottom=bottom;this.required=required;}
    public int savedId(){return savedId;}
    public String id(){return name;}
    public String translationKey(){return "realm.earths_core."+name;}
    public Discovery discovery(){return required;}
    public ResourceKey<Level> dimension(){return this==SURFACE?Level.OVERWORLD:ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,name));}
    public int order(){return ORDER.indexOf(this);}
    public DeepLayer above(){return order()>0?ORDER.get(order()-1):null;}
    public DeepLayer below(){return order()<ORDER.size()-1?ORDER.get(order()+1):null;}
    public static DeepLayer fromId(int id){for(var layer:values())if(layer.savedId==id)return layer;return null;}
    public static DeepLayer fromName(String name){for(var layer:values())if(layer.name.equals(name))return layer;throw new IllegalArgumentException("Unknown deep slice: "+name);}
    public static DeepLayer at(ResourceKey<Level> key){for(var layer:values())if(layer.dimension().equals(key))return layer;return null;}
    public double depth(GeologicalColumn column,int y,LevelHeightAccessor height){
        if(this==SURFACE)return 0;
        double fraction=Math.clamp((height.getMaxBuildHeight()-2.0-y)/(height.getHeight()-3.0),0,1);
        double start=this==MANTLE?column.province().mohoDepthMetres():top;
        return start+(bottom-start)*fraction;
    }
}
