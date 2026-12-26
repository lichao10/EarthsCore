package com.liulichaoxi.earthscore.world;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/** Static compressed geological sections. No tick code, generated-cell save or auto-healing. */
public final class DeepSliceChunkGenerator extends ChunkGenerator {
    public static final MapCodec<DeepSliceChunkGenerator> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
        BiomeSource.CODEC.fieldOf("biome_source").forGetter(g->g.biomeSource),
        Codec.STRING.xmap(DeepLayer::fromName,DeepLayer::id).fieldOf("layer").forGetter(g->g.layer),
        Codec.intRange(1,2).optionalFieldOf("geology_version",2).forGetter(g->g.version)
    ).apply(i,DeepSliceChunkGenerator::new));
    private final DeepLayer layer;
    private volatile long seed;
    private volatile int version;
    public DeepSliceChunkGenerator(BiomeSource source,DeepLayer layer,int version){super(source);if(layer==DeepLayer.SURFACE)throw new IllegalArgumentException("Surface keeps vanilla generation");this.layer=layer;this.version=version;}
    public DeepLayer layer(){return layer;}
    public int geologyVersion(){return version;}
    public void configureGeology(int version){if(version!=1&&version!=2)throw new IllegalArgumentException("Geology version");this.version=version;}
    @Override protected MapCodec<? extends ChunkGenerator> codec(){return CODEC;}
    @Override public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> lookup,RandomState random,long seed){this.seed=seed;return ChunkGeneratorStructureState.createForFlat(random,seed,biomeSource,Stream.empty());}
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender,RandomState random,StructureManager structures,ChunkAccess chunk){
        var pos=new BlockPos.MutableBlockPos();var surface=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);var floor=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        int x0=chunk.getPos().getMinBlockX(),z0=chunk.getPos().getMinBlockZ();
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            var column=GeologyGenerator.generate(seed,x0+x,z0+z,version);
            for(int y=chunk.getMinBuildHeight();y<chunk.getMaxBuildHeight();y++){
                var state=material(column,y,chunk);chunk.setBlockState(pos.set(x,y,z),state,false);surface.update(x,y,z,state);floor.update(x,y,z,state);
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }
    public BlockState generatedState(int x,int y,int z,LevelHeightAccessor height){return material(GeologyGenerator.generate(seed,x,z,version),y,height);}
    private BlockState material(GeologicalColumn column,int y,LevelHeightAccessor height){
        if(y==height.getMinBuildHeight()||y==height.getMaxBuildHeight()-1)return Blocks.BEDROCK.defaultBlockState();
        if(layer==DeepLayer.OUTER_CORE)return ModContent.CORE_MELT_BLOCK.get().defaultBlockState();
        if(layer==DeepLayer.INNER_CORE)return rock(RockType.IRON_NICKEL);
        double x=column.x(),z=column.z(),depth=layer.depth(column,y,height);
        double phase=GeologyGenerator.noise(seed+7189,x,z,512)*Math.PI*2;
        double folded=y+9*Math.sin((x+z*.63)/38+phase)+3*Math.sin((x-z)/17+phase*.5);
        if(layer==DeepLayer.LOWER_MANTLE){
            // These blocks depict a heterogeneous solid mineral assemblage, not pure global strata.
            if(depth>2_690_000&&GeologyGenerator.noise(seed+7201,x,z,192)<.68)return rock(RockType.POST_PEROVSKITE);
            return rock(Math.floorMod((int)Math.floor(folded/2.7),7)==0?RockType.FERROPERICLASE:RockType.BRIDGMANITE);
        }
        double warpedDepth=depth+12_000*Math.sin((x+z*.35)/64+phase);
        if(depth<200_000&&column.province().surfaceHeatFlow()>95&&GeologyGenerator.noise(seed+7211,x,z,192)>.62
            &&Math.abs(y-(height.getMaxBuildHeight()-24+8*Math.sin(x/27+phase)+4*Math.cos(z/31)))<1.8)
            return Blocks.LAVA.defaultBlockState(); // Limited melt intrusions frozen into the initial geological geometry.
        if(depth>80_000&&warpedDepth<EarthProfile.TRANSITION_TOP&&GeologyGenerator.noise(seed+7229,x,z,256)>.4
            &&Math.floorMod((int)Math.floor(folded/3.5),13)==0)return rock(RockType.ECLOGITE);
        return rock(warpedDepth<EarthProfile.TRANSITION_TOP?RockType.PERIDOTITE:RockType.RINGWOODITE);
    }
    private static BlockState rock(RockType rock){return ModContent.DEEP_ROCKS.get(rock).get().defaultBlockState();}
    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor height,RandomState random){var states=new BlockState[height.getHeight()];var column=GeologyGenerator.generate(seed,x,z,version);for(int i=0;i<states.length;i++)states[i]=material(column,height.getMinBuildHeight()+i,height);return new NoiseColumn(height.getMinBuildHeight(),states);}
    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor height,RandomState random){return height.getMaxBuildHeight();}
    @Override public int getSpawnHeight(LevelHeightAccessor height){return height.getMaxBuildHeight()-5;}
    @Override public int getMinY(){return 0;}
    @Override public int getGenDepth(){return 128;}
    @Override public int getSeaLevel(){return 0;}
    @Override public void buildSurface(WorldGenRegion level,StructureManager structures,RandomState random,ChunkAccess chunk){}
    @Override public void applyCarvers(WorldGenRegion level,long seed,RandomState random,BiomeManager biomes,StructureManager structures,ChunkAccess chunk,GenerationStep.Carving step){}
    @Override public void spawnOriginalMobs(WorldGenRegion level){}
    @Override public void addDebugScreenInfo(List<String> info,RandomState random,BlockPos pos){info.add("Compressed deep slice: "+layer.id()+" / geology "+version);}
}
