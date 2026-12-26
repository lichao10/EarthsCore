package com.liulichaoxi.earthscore.production;

import com.liulichaoxi.earthscore.geology.*;

/** Shared-source gameplay estimate derived from the already persisted finite reserve, not a pressure measurement. */
public final class ProductionPressure {
    public record State(double referenceKPa,double reservoirKPa,int backPressureKPa,double drive){
        public boolean blocked(){return drive<=0;}
    }
    public static State of(Reservoir source,double remainingFraction,int backPressureKPa){
        double fraction=Double.isFinite(remainingFraction)?Math.clamp(remainingFraction,0,1):0;
        // A water-equivalent reference keeps all wells sharing this source on the same basis.
        // 20% residual pressure is the existing 50/250 base-flow floor; the reserve still reaches zero.
        double reference=Math.max(1,source.topMetres())*9.81,pressure=reference*(.2+.8*fraction);
        double ratio=Math.clamp(backPressureKPa/pressure,0,1);
        double drive=backPressureKPa==0?1:source.fluid()==FluidKind.NATURAL_GAS?1-ratio*ratio:1-ratio;
        return new State(reference,pressure,backPressureKPa,drive);
    }
    private ProductionPressure(){}
}
