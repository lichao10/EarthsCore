package com.liulichaoxi.earthscore.drilling;

/** Simplified operating choices; factors are game balance, not real drill-string loads. */
public record DrillingProfile(int mode,double rateFactor,double powerFactor,int mudMb,double wearFactor) {
    public static DrillingProfile of(int mode){return switch(mode){
        case 1->new DrillingProfile(1,.65,.8,15,.6);
        case 2->new DrillingProfile(2,1.3,1.5,30,1.4);
        default->new DrillingProfile(0,1,1,20,1);
    };}
    public static DrillingProfile of(Borehole well){
        var strategy=of(well.projectMode);double load=well.drillLoad/100.0;
        return new DrillingProfile(strategy.mode,strategy.rateFactor*load,strategy.powerFactor*load,strategy.mudMb,strategy.wearFactor*load*load);
    }
    public int basePower(int technologyPower){return (int)Math.ceil(technologyPower*powerFactor);}
    public int basePower(DrillingTechnology technology){return basePower(technology.power());}
    public int bitDamage(double hardness,double metres,DrillingTechnology technology){return Math.max(1,(int)Math.ceil(hardness*metres/technology.metresPerDamage()*wearFactor));}
}
