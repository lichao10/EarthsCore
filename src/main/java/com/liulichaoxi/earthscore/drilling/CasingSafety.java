package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.geology.GeologicalColumn;

/** Pressure and temperature are checked at each installed section's deepest point. */
public final class CasingSafety {
    public static boolean check(Borehole well,GeologicalColumn column,boolean accidents){
        WellStatus warning=accidents?warning(well,column):null;
        if(warning!=null){well.status=warning;if(++well.casingRatingCycles>=3)DrillSimulation.fail(well,WellStatus.CASING_FAILURE,30);return false;}
        well.casingRatingCycles=0;return true;
    }
    public static WellStatus warning(Borehole well,GeologicalColumn column){WellStatus warning=null;for(var section:well.sections){double bottom=Math.min(well.depth,section.bottom());if(column.pressureAt(bottom)>section.grade().pressure())warning=WellStatus.CASING_PRESSURE_WARNING;else if(column.temperatureAt(bottom)>section.grade().temperature()&&warning==null)warning=WellStatus.CASING_HEAT_WARNING;}return warning;}
    private CasingSafety(){}
}
