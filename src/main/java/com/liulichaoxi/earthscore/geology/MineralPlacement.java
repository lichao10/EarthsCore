package com.liulichaoxi.earthscore.geology;

import com.liulichaoxi.earthscore.Config;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.*;
import com.liulichaoxi.earthscore.registry.ModGeology;
import java.util.*;

/** Filters existing ores or adds separate regional veins; never replaces a player's generated chunks. */
public final class MineralPlacement extends PlacementFilter {
    public static final MapCodec<MineralPlacement> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
        Codec.STRING.fieldOf("mineral").forGetter(p->p.mineral),Codec.BOOL.optionalFieldOf("regional",false).forGetter(p->p.regional),
        Codec.STRING.listOf().optionalFieldOf("provinces",List.of()).forGetter(p->p.provinces),Codec.doubleRange(0,1).optionalFieldOf("chance",1.0).forGetter(p->p.chance)
    ).apply(i,MineralPlacement::new));
    private final String mineral;private final boolean regional;private final List<String> provinces;private final double chance;
    public MineralPlacement(String mineral,boolean regional,List<String> provinces,double chance){this.mineral=mineral;this.regional=regional;this.provinces=List.copyOf(provinces);this.chance=chance;}
    public static boolean enabled(String mineral){var option=Config.MINERAL_GENERATION.get(mineral);return option!=null&&option.get();}
    public static boolean prefers(long seed,int x,int z,List<String> provinces){return provinces.contains(TectonicGeology.province(seed,x,z).type().name().toLowerCase(Locale.ROOT));}
    @Override protected boolean shouldPlace(PlacementContext context,RandomSource random,BlockPos pos){
        if(!enabled(mineral))return false;if(!regional)return true;
        if(!Config.REGIONAL_ORE_BONUS.get()||GeologyWorlds.version(context.getLevel().getLevel())!=2)return false;
        return prefers(context.getLevel().getSeed(),pos.getX(),pos.getZ(),provinces)&&random.nextDouble()<chance;
    }
    public PlacementModifierType<?> type(){return ModGeology.MINERAL_PLACEMENT.get();}
}
