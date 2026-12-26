package com.liulichaoxi.earthscore.geology;

import java.util.*;

/** Version 2: blended province fields and two continuous, intersecting fault families. */
public final class TectonicGeology {
    private static final GeoProvinceType[] TYPES={GeoProvinceType.SEDIMENTARY_BASIN,GeoProvinceType.CRATON,GeoProvinceType.RIFT_ZONE,GeoProvinceType.VOLCANIC_PROVINCE,GeoProvinceType.OROGENIC_BELT};
    private static final double[] MOHO={31000,45000,25000,30000,49000},HEAT={54,42,108,138,72},FRACTURE={.26,.12,.57,.48,.62};
    private record Fields(double[] weights,GeoProvince province,FaultZone fault,double gradient,double fracture,double pressure){}
    private static Fields fields(long seed,double x,double z){
        double[] weights=new double[5];double sum=0;int best=0;
        for(int i=0;i<5;i++){double score=GeologyGenerator.noise(seed+3101+i*131,x,z,4096+i*256);weights[i]=Math.exp(score*10);sum+=weights[i];if(weights[i]>weights[best])best=i;}
        double moho=0,heat=0,fracture=0;for(int i=0;i<5;i++){weights[i]/=sum;moho+=MOHO[i]*weights[i];heat+=HEAT[i]*weights[i];fracture+=FRACTURE[i]*weights[i];}
        FaultZone fault=fault(seed,x,z,.25+.75*(weights[2]+weights[3]+weights[4]));
        double texture=GeologyGenerator.noise(seed+3207,x,z,1536);
        moho+=2500*(GeologyGenerator.noise(seed+3211,x,z,4096)-.5)+fault.layerOffsetMetres();heat+=12*texture+16*fault.activity();
        fracture=Math.clamp(fracture+.16*GeologyGenerator.noise(seed+3217,x,z,512)+.25*fault.activity(),.1,.92);
        double pressure=1.04+.13*weights[0]+.07*fault.activity()+.05*GeologyGenerator.noise(seed+3221,x,z,768);
        return new Fields(weights,new GeoProvince(TYPES[best],moho,heat),fault,18+.32*heat+5*fault.activity(),fracture,pressure);
    }
    public static GeoProvince province(long seed,int x,int z){return fields(seed,x,z).province;}
    public static FaultZone fault(long seed,int x,int z){return fields(seed,x,z).fault;}
    /** A defensive snapshot for additional pure profiles; the existing field calculations stay unchanged. */
    static double[] provinceWeights(long seed,int x,int z){return fields(seed,x,z).weights.clone();}
    private static FaultZone fault(long seed,double x,double z,double susceptibility){
        double totalOffset=0,activity=0,nearest=Double.POSITIVE_INFINITY;String id="";int strike=0;
        for(int family=0;family<2;family++){
            double angle=(.18+GeologyGenerator.noise(seed+3301,0,0,1)*.6+family*.47)*Math.PI;
            double spacing=4096+family*1024,phase=GeologyGenerator.noise(seed+3307+family,0,0,1)*spacing;
            double u=x*Math.cos(angle)+z*Math.sin(angle)+phase+600*(GeologyGenerator.noise(seed+3313+family,x,z,8192)-.5);
            long band=Math.round(u/spacing);double signed=u-band*spacing,distance=Math.abs(signed);
            double strength=Math.exp(-Math.pow(distance/260,2))*susceptibility;activity=1-(1-activity)*(1-strength);
            totalOffset+=180*Math.tanh(Math.sin(u*2*Math.PI/spacing)*spacing/(2*Math.PI*240))*susceptibility;
            if(distance<nearest){nearest=distance;id="v2:fault:"+family+":"+band;strike=Math.floorMod((int)Math.round(angle*180/Math.PI+90),180);}
        }
        return new FaultZone(id,nearest,activity,totalOffset,strike);
    }
    public static GeologicalColumn generate(long seed,int x,int z){
        var f=fields(seed,x,z);double basin=f.weights[0],rift=f.weights[2];
        double a=Math.clamp(Math.rint(100+350*GeologyGenerator.noise(seed+3401,x,z,768)+650*basin+300*rift+f.fault.layerOffsetMetres()*.2),60,1700);
        double b=Math.rint(a+180+900*basin+400*rift+150*GeologyGenerator.noise(seed+3407,x,z,1024));
        double c=Math.rint(b+200+650*basin+200*GeologyGenerator.noise(seed+3413,x,z,1536));
        GeoProvinceType type=f.province.type();RockType surface=type==GeoProvinceType.VOLCANIC_PROVINCE?RockType.BASALT:type==GeoProvinceType.OROGENIC_BELT?RockType.SCHIST:RockType.SANDSTONE;
        RockType middle=type==GeoProvinceType.OROGENIC_BELT?RockType.GNEISS:type==GeoProvinceType.VOLCANIC_PROVINCE?RockType.BASALT:RockType.SHALE;
        RockType lower=type==GeoProvinceType.CRATON?RockType.GNEISS:type==GeoProvinceType.RIFT_ZONE?RockType.BASALT:RockType.LIMESTONE;
        RockType basement=type==GeoProvinceType.VOLCANIC_PROVINCE||type==GeoProvinceType.RIFT_ZONE?RockType.BASALT:type==GeoProvinceType.OROGENIC_BELT?RockType.GNEISS:RockType.GRANITE;
        List<Stratum> strata=List.of(new Stratum(0,a,surface),new Stratum(a,b,middle),new Stratum(b,c,lower),new Stratum(c,5000,basement));
        var reservoir=reservoir(seed,x,z);if(reservoir.isPresent()&&reservoir.get().fluid()!=FluidKind.HOT_WATER)strata=sedimentaryTrap(strata,reservoir.get());
        var cell=new GeoCell(Math.floorDiv(x,128),Math.floorDiv(z,128),f.fracture,f.pressure,f.gradient);
        return new GeologicalColumn(x,z,f.province,cell,strata,reservoir,f.fault,2);
    }
    private static Optional<Reservoir> reservoir(long seed,int x,int z){
        int cx=Math.floorDiv(x,512),cz=Math.floorDiv(z,512);double centerX=cx*512.0+256,centerZ=cz*512.0+256;
        double rx=190+20*GeologyGenerator.noise(seed+3491,cx,cz,1),rz=170+30*GeologyGenerator.noise(seed+3497,cx,cz,1);
        if(Math.pow((x-centerX)/rx,2)+Math.pow((z-centerZ)/rz,2)>1)return Optional.empty();
        var f=fields(seed,centerX,centerZ);
        double chance=GeologyGenerator.noise(seed+3501,cx,cz,1),sedimentary=f.weights[0]+.8*f.weights[2];FluidKind kind;
        if((f.province.type()==GeoProvinceType.RIFT_ZONE||f.province.type()==GeoProvinceType.VOLCANIC_PROVINCE)&&chance<.65+.22*f.fault.activity())kind=FluidKind.HOT_WATER;
        else if(f.province.type()==GeoProvinceType.SEDIMENTARY_BASIN&&sedimentary>.4&&chance<.58+.16*f.fault.activity())kind=chance<.36?FluidKind.OIL:FluidKind.NATURAL_GAS;
        else if(f.province.type()==GeoProvinceType.RIFT_ZONE&&sedimentary>.55&&chance<.9)kind=FluidKind.NATURAL_GAS;
        else return Optional.empty();
        int top=650+(int)(GeologyGenerator.noise(seed+3511,cx,cz,1)*3200),bottom=top+140+(int)(GeologyGenerator.noise(seed+3517,cx,cz,1)*350);
        long volume=500000+(long)(GeologyGenerator.noise(seed+3527,cx,cz,1)*1500000);
        return Optional.of(new Reservoir("v2:"+cx+":"+cz+":"+kind.id(),kind,top,bottom,volume));
    }
    private static List<Stratum> sedimentaryTrap(List<Stratum> strata,Reservoir r){
        List<Stratum> result=new ArrayList<>();double roof=r.topMetres()-80,floor=r.bottomMetres();
        for(var layer:strata){double top=layer.topMetres(),bottom=layer.bottomMetres();if(bottom<=roof||top>=floor)result.add(layer);else{if(top<roof)result.add(new Stratum(top,roof,layer.rock()));if(Math.max(top,roof)<Math.min(bottom,r.topMetres()))result.add(new Stratum(Math.max(top,roof),Math.min(bottom,r.topMetres()),RockType.SHALE));if(Math.max(top,r.topMetres())<Math.min(bottom,floor))result.add(new Stratum(Math.max(top,r.topMetres()),Math.min(bottom,floor),RockType.SANDSTONE));if(bottom>floor)result.add(new Stratum(floor,bottom,layer.rock()));}}
        return List.copyOf(result);
    }
    private TectonicGeology(){}
}
