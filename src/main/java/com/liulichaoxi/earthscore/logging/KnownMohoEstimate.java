package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.research.ScientificData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import java.util.*;

/** A candidate interface bracketed by paid core analyses, never the generated Moho or a unique inversion. */
public final class KnownMohoEstimate {
    public static final int MAX_BRACKET_METRES=8000,UNCERTAINTY_METRES=5000,LOCAL_RADIUS=8;
    private static final Set<String> CRUST=Set.of("sandstone","shale","limestone","granite","basalt","gneiss","schist","gabbro","granulite");
    private KnownMohoEstimate(){}

    /** Retains the legacy index's hundred-metre units. Zero means that no supported candidate is known. */
    public static int encoded(ServerLevel level,int x,int z,UUID selectedWell){
        if(!level.dimension().equals(Level.OVERWORLD))return 0;
        var data=GeologySavedData.get(level);GeologySavedData.WellEntry selected=null;
        if(selectedWell!=null){
            var existing=data.existingWell(x,z);if(existing.isEmpty()||!existing.get().id.equals(selectedWell))return 0;
            selected=new GeologySavedData.WellEntry(x,z,existing.get());
        }else for(var entry:data.nearbyWells(x,z)){
            long dx=(long)entry.x()-x,dz=(long)entry.z()-z;
            if(Math.abs(dx)<=LOCAL_RADIUS&&Math.abs(dz)<=LOCAL_RADIUS&&dx*dx+dz*dz<=LOCAL_RADIUS*LOCAL_RADIUS){selected=entry;break;}
        }
        if(selected==null)return 0;
        var samples=new LinkedHashMap<UUID,KnownSectionBuilder.Sample>();var dimension=level.dimension().location();
        for(var source:LocatedAnalysisData.get(level).forWell(dimension,selected.well().id))add(samples,source,selected);
        for(var aggregate:ScientificData.get(level).fieldAnalyses()){
            var source=LocatedAnalysisData.historicalPoint(aggregate);
            if(source.isPresent()&&source.get().dimension().equals(dimension))add(samples,source.get(),selected);
        }
        return fromSamples(List.copyOf(samples.values()));
    }

    private static void add(Map<UUID,KnownSectionBuilder.Sample> result,LocatedAnalysisData.Entry source,GeologySavedData.WellEntry well){
        if(source.supported()&&Objects.equals(source.well(),well.well().id)&&source.x()==well.x()&&source.z()==well.z()
                &&source.depth()>=5000&&source.depth()<=Math.min(WellLogPoint.MAX_DEPTH,well.well().depth)
                &&Set.of("borehole","autonomous_probe").contains(source.source()))result.putIfAbsent(source.id(),source.sample());
    }

    /** Only a finite same-well, same-model core bracket is interpreted; sonic or shallow confidence is insufficient. */
    public static int fromSamples(List<KnownSectionBuilder.Sample> samples){
        if(samples.isEmpty()||samples.size()>LocatedAnalysisData.MAX_RECORDS)return 0;
        var first=samples.getFirst();var atDepth=new TreeMap<Integer,Set<String>>();
        for(var sample:samples){
            if(!sample.well().equals(first.well())||!sample.dimension().equals(first.dimension())
                    ||sample.generationVersion()!=first.generationVersion()||sample.deepCrustVersion()!=first.deepCrustVersion())return 0;
            if(sample.depth()>=5000&&sample.depth()<=WellLogPoint.MAX_DEPTH)atDepth.computeIfAbsent(sample.depth(),key->new HashSet<>()).add(sample.rock());
        }
        int crust=-1,mantle=Integer.MAX_VALUE;
        for(var entry:atDepth.entrySet()){
            if(entry.getValue().size()!=1)return 0;
            String rock=entry.getValue().iterator().next();
            if(CRUST.contains(rock))crust=Math.max(crust,entry.getKey());
            else if(rock.equals("peridotite"))mantle=Math.min(mantle,entry.getKey());
            // Eclogite can occur in crust and mantle; it is deliberately not treated as a unique interface indicator.
        }
        if(crust<0||mantle==Integer.MAX_VALUE||mantle<=crust||mantle-crust>MAX_BRACKET_METRES)return 0;
        // Half-width <=4 km plus <=0.5 km display rounding stays inside the explicitly displayed +/-5 km.
        return (int)Math.round((crust+(mantle-crust)/2.0)/1000.0)*10;
    }
}
