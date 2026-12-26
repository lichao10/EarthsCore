package com.liulichaoxi.earthscore.production;

import com.liulichaoxi.earthscore.geology.*;
import java.util.Optional;

/** Immutable virtual source potential, not a replacement for conventional reservoirs or a discovery record. */
public record ShaleResource(String id, FluidKind product, long initialVolume) {
    public static final int CATALOG_VERSION=1,CELL_SIZE=512,MIN_DEPTH=600,MAX_DEPTH=3500;

    public ShaleResource {
        if(!validId(id)||(product!=FluidKind.OIL&&product!=FluidKind.NATURAL_GAS)
                ||initialVolume<500_000||initialVolume>1_500_000)throw new IllegalArgumentException("Invalid shale resource");
    }
    public static boolean validId(String id){return id!=null&&id.matches("shale:v1:g[12]:-?[0-9]{1,6}:-?[0-9]{1,6}");}
    public static Optional<ShaleResource> at(long seed,int x,int z,int depth,int geologyVersion,int deepVersion,int catalogVersion){
        if(catalogVersion!=CATALOG_VERSION)throw new IllegalArgumentException("Unsupported shale catalogue");
        if(Math.abs((long)x)>29_999_984||Math.abs((long)z)>29_999_984||depth<MIN_DEPTH||depth>MAX_DEPTH)return Optional.empty();
        var column=GeologyGenerator.generate(seed,x,z,geologyVersion,deepVersion);
        // A thin conventional trap seal is not a commercially useful source-rock interval.
        if(column.province().type()!=GeoProvinceType.SEDIMENTARY_BASIN
                ||column.rockAt(depth)!=RockType.SHALE
                ||column.strata().stream().noneMatch(s->s.rock()==RockType.SHALE&&s.contains(depth)&&s.bottomMetres()-s.topMetres()>=160)
                ||column.reservoir().filter(r->depth>=r.topMetres()-100&&depth<=r.bottomMetres()+100).isPresent()
                ||column.temperatureAt(depth)<35||column.temperatureAt(depth)>185)return Optional.empty();
        int cx=Math.floorDiv(x,CELL_SIZE),cz=Math.floorDiv(z,CELL_SIZE);
        double centerX=(double)cx*CELL_SIZE+CELL_SIZE/2.0,centerZ=(double)cz*CELL_SIZE+CELL_SIZE/2.0;
        double organic=GeologyGenerator.noise(seed+91_127,centerX,centerZ,1536);
        // A fixed maturity proxy stands for unmodelled burial history; current temperature is not a gas/oil threshold.
        double maturity=GeologyGenerator.noise(seed+91_139,centerX,centerZ,1024);
        if(organic<.48||maturity<.25||maturity>.88)return Optional.empty();
        var product=maturity>.64?FluidKind.NATURAL_GAS:FluidKind.OIL;
        long volume=500_000+(long)(1_000_000*GeologyGenerator.noise(seed+91_153,centerX,centerZ,512));
        return Optional.of(new ShaleResource("shale:v1:g"+geologyVersion+":"+cx+":"+cz,product,volume));
    }
}
