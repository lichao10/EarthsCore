package com.liulichaoxi.earthscore.survey;

import com.liulichaoxi.earthscore.machine.MachineKind;
import java.util.Locale;

/** Distinct measured quantities. They are evidence, never reservoir-type detectors. */
public enum SurveyMethod {
    SEISMIC(1,0,5000,5000),GRAVITY(10,360,5000,20000),MAGNETIC(10,440,1500,5000),ELECTROMAGNETIC(10,700,300,1500);
    private final int scale,energy,shallow,deep;
    SurveyMethod(int scale,int energy,int shallow,int deep){this.scale=scale;this.energy=energy;this.shallow=shallow;this.deep=deep;}
    public int scale(){return scale;}
    public int stepEnergy(int profile){return energy*(profile==0?1:2);}
    public int sensitivityDepth(int profile){return profile==0?shallow:deep;}
    public String id(){return name().toLowerCase(Locale.ROOT);}
    public String translationKey(){return "survey.earths_core.method."+id();}
    public static SurveyMethod forMachine(MachineKind kind){return switch(kind){case GRAVIMETER->GRAVITY;case MAGNETOMETER->MAGNETIC;case ELECTROMAGNETIC_SURVEYOR->ELECTROMAGNETIC;default->null;};}
}
