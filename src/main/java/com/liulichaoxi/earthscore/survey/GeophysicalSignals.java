package com.liulichaoxi.earthscore.survey;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.geology.*;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Representative forward responses; no inversion or exact resource identification is claimed. */
public final class GeophysicalSignals {
    public static List<SurveyEvidence> acquire(GeologySavedData data,long seed,BlockPos source,String device,SurveyMethod method,int profile,int interference,long time,UUID acquisition){
        int cx=Math.floorDiv(source.getX(),128),cz=Math.floorDiv(source.getZ(),128),reach=profile==0?1:2,maxDepth=method.sensitivityDepth(profile);var result=new ArrayList<SurveyEvidence>();
        for(int dz=-reach;dz<=reach;dz++)for(int dx=-reach;dx<=reach;dx++){
            int x=(cx+dx)*128+64,z=(cz+dz)*128+64;var c=data.column(seed,x,z);double weight=0,density=0,susceptibility=0,conductivity=0;
            for(int i=0;i<16;i++){
                double d=(i+.5)*maxDepth/16.0,w=Math.exp(-d/(maxDepth*.52));var rock=c.rockAt(d);weight+=w;density+=density(rock)*w;
                susceptibility+=susceptibility(rock)*Math.max(0,1-c.temperatureAt(d)/580.0)*w;
                double bulk=conductivity(rock)*(1+c.cell().fracture())*(1+.002*Math.max(0,c.temperatureAt(d)-15));
                if(c.reservoir().filter(r->r.contains(d)).isPresent())bulk+=c.reservoir().get().fluid()==FluidKind.HOT_WATER?80:c.reservoir().get().fluid()==FluidKind.OIL?4:2;
                conductivity+=bulk*w;
            }
            double edge=Math.hypot(dx,dz)/(reach*Math.sqrt(2));double value,uncertainty;
            switch(method){
                case GRAVITY->{value=24*(density/weight-2.67)+(35000-c.province().mohoDepthMetres())*.001;uncertainty=1.4+edge*2+c.cell().fracture()*1.5+interference*.35;}
                case MAGNETIC->{value=24000*susceptibility/weight*Math.sin((x-z*.43)/720.0)+interference*9;uncertainty=18+edge*22+c.cell().fracture()*15+interference*10;}
                case ELECTROMAGNETIC->{value=conductivity/weight+interference*3;uncertainty=Math.max(1.5,value*.13)+edge*3+interference*2;}
                default->throw new IllegalArgumentException("Seismic evidence uses the existing array estimator");
            }
            // Repeating an identical survey cannot reroll a signal or shrink its systematic uncertainty.
            double error=(GeologyGenerator.noise(seed+0xA519L+method.ordinal()*911L+profile*131L,x,z,128)-.5)*1.3*uncertainty;
            int confidence=Math.clamp((int)((76-edge*17-interference-(profile==1?4:0))*Config.SURVEY_ACCURACY.get()),25,90);
            int estimate=Math.clamp((int)Math.round((value+error)*method.scale()),method==SurveyMethod.ELECTROMAGNETIC?0:-30000,30000),u=Math.clamp((int)Math.ceil(uncertainty*method.scale()),1,30000);
            result.add(new SurveyEvidence(acquisition,method,device,profile,cx+dx,cz+dz,source,(cx-reach)*128,(cx+reach+1)*128-1,(cz-reach)*128,(cz+reach+1)*128-1,0,maxDepth,estimate,u,confidence,interference,time,c.generationVersion(),c.deepCrustVersion()));
        }
        return List.copyOf(result);
    }
    private static double density(RockType r){return switch(r){case SANDSTONE->2.35;case SHALE->2.45;case LIMESTONE->2.65;case GRANITE->2.70;case BASALT->2.95;case GNEISS->2.80;case SCHIST->2.75;case PERIDOTITE->3.30;case RINGWOODITE->3.60;case BRIDGMANITE->4.10;case ECLOGITE->3.45;case FERROPERICLASE->3.80;case POST_PEROVSKITE->4.20;case LIQUID_IRON_NICKEL->11.1;case IRON_NICKEL->12.8;case GABBRO->3.00;case GRANULITE->2.95;};}
    private static double susceptibility(RockType r){return switch(r){case BASALT->.015;case GRANITE->.002;case GNEISS->.0028;case SCHIST->.0012;case SANDSTONE->.00025;case SHALE->.0004;case LIMESTONE->.00008;case GABBRO->.010;case GRANULITE->.0018;default->.001;};}
    private static double conductivity(RockType r){return switch(r){case SHALE->45;case SANDSTONE->10;case LIMESTONE->3;case GRANITE->.6;case BASALT->.7;case GNEISS->.9;case SCHIST->1.5;case GABBRO->.65;case GRANULITE->.8;default->1;};}
    private GeophysicalSignals(){}
}
