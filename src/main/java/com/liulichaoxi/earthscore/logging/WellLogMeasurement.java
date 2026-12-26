package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.geology.*;

/** Representative forward response, not a unique inversion or a real instrument rated to 60 km. */
public final class WellLogMeasurement {
    private WellLogMeasurement(){}
    private static double sonicSlowness(RockType rock){
        // Gameplay reference values in microseconds/metre. They are not measured coefficients.
        return switch(rock){
            case SANDSTONE->280;case SHALE->320;case LIMESTONE->190;case GRANITE->175;
            case BASALT,GABBRO->155;case GNEISS->165;case SCHIST->195;case GRANULITE->150;
            case ECLOGITE->130;case PERIDOTITE->125;case RINGWOODITE->115;
            case BRIDGMANITE,FERROPERICLASE,POST_PEROVSKITE->100;
            case LIQUID_IRON_NICKEL->200;case IRON_NICKEL->110;
        };
    }
    public static WellLogPoint acquire(long seed,WellLogRun run,GeologicalColumn column,int casingDepth,int integrity,long now){
        int depth=run.nextDepth();
        if(!run.due(now)||column.x()!=run.wellPos.getX()||column.z()!=run.wellPos.getZ()
                ||column.generationVersion()!=run.generationVersion||column.deepCrustVersion()!=run.deepCrustVersion
                ||integrity<0||integrity>100||casingDepth<0)throw new IllegalArgumentException("Acquisition does not match the actual fixed run");
        double complexity=column.fault().activity();
        double uncertainty=1+complexity+(100-integrity)/100.0+(casingDepth<depth?.5:0);
        double temperatureError=25*uncertainty;
        double referencePressure=column.pressureAt(depth),pressureError=Math.max(1,referencePressure*.02)*uncertainty;
        double referenceSonic=sonicSlowness(column.rockAt(depth)),sonicError=referenceSonic*.08*uncertainty;
        // Systematic location/depth/model bias: a new run, tool or device cannot reroll it.
        double temperatureBias=bias(seed+0x4C4F4701L,run,depth),pressureBias=bias(seed+0x4C4F4702L,run,depth),sonicBias=bias(seed+0x4C4F4703L,run,depth);
        int quality=Math.clamp((int)Math.round(100-(uncertainty-1)*30),1,100);
        return new WellLogPoint(WellLogPoint.stableId(run.well,run.dimension,depth,run.generationVersion,run.deepCrustVersion,run.measurementVersion),
                run.id,run.well,run.dimension,run.wellPos,depth,
                Math.max(0,column.temperatureAt(depth)+temperatureBias*temperatureError),Math.max(0,referencePressure+pressureBias*pressureError),
                Math.max(1,referenceSonic+sonicBias*sonicError),temperatureError,pressureError,sonicError,quality,
                casingDepth,integrity,run.generationVersion,run.deepCrustVersion,run.measurementVersion,now);
    }
    private static double bias(long seed,WellLogRun run,int depth){
        return 2*GeologyGenerator.noise(seed+depth*31L+run.measurementVersion*1009L,run.wellPos.getX(),run.wellPos.getZ(),128)-1;
    }
}
