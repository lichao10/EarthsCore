package com.liulichaoxi.earthscore.drilling;
import com.liulichaoxi.earthscore.geology.GeologicalColumn;
import com.liulichaoxi.earthscore.geology.EarthLayer;
import com.liulichaoxi.earthscore.geology.EarthProfile;
/** One second of drilling. Every failure follows a measurable condition and three warning cycles. */
public final class DrillSimulation {
    public record Controls(double metresPerSecond, int maxDepth, boolean cooled, boolean bop, boolean accidents, double efficiency,
                           int tier,double coolingFraction,boolean stabilized,int unsupportedLimit,double temperatureLimit) {
        public Controls(double rate,int max,boolean cooled,boolean bop,boolean accidents,double efficiency){this(rate,max,cooled,bop,accidents,efficiency,0,.35,false,800,180);}
    }
    private DrillSimulation() {}
    public static boolean step(Borehole w, GeologicalColumn column, Controls controls) {
        if (!w.active || w.status.failed()) return false;
        w.pressure = column.pressureAt(w.depth);
        double bottomPressure = w.depth * .00981 * w.mudWeight;
        w.temperature = column.temperatureAt(w.depth);
        w.bitTemperature = controls.cooled() ? 15 + (w.temperature - 15) * controls.coolingFraction() : w.temperature;
        if(!CasingSafety.check(w,column,controls.accidents()))return false;
        if (controls.accidents() && column.layerAt(w.depth)==EarthLayer.CRUST && w.depth > 100 && (bottomPressure < column.porePressureAt(w.depth) || bottomPressure > column.fracturePressureAt(w.depth))) {
            boolean loss=bottomPressure>column.fracturePressureAt(w.depth);w.status = loss?WellStatus.LOSS_WARNING:WellStatus.PRESSURE_WARNING;
            if (++w.unsafePressureCycles >= 3) fail(w,loss?WellStatus.LOST_CIRCULATION:controls.bop() ? WellStatus.SHUT_IN : WellStatus.BLOWOUT,loss?15:controls.bop() ? 5 : 40);
            return false;
        }
        w.unsafePressureCycles = 0;
        if (controls.accidents() && w.depth - w.casingDepth > controls.unsupportedLimit() && column.cell().fracture() > .42) {
            w.status = WellStatus.CASING_WARNING;
            if (++w.unsupportedCycles >= 3) fail(w, WellStatus.COLLAPSE, 35);
            return false;
        }
        w.unsupportedCycles = 0;
        if(controls.accidents()&&column.layerAt(w.depth)!=EarthLayer.CRUST&&!controls.stabilized()){
            w.status=WellStatus.CREEP_WARNING;if(++w.creepCycles>=3)fail(w,WellStatus.CREEP_COLLAPSE,45);return false;
        }
        w.creepCycles=0;
        if (controls.accidents() && w.bitTemperature > controls.temperatureLimit()) {
            w.status = WellStatus.HEAT_WARNING;
            if (++w.hotCycles >= 3) fail(w, WellStatus.OVERHEATED, 20);
            return false;
        }
        w.hotCycles = 0;
        if (w.bitWear >= 100) { fail(w, WellStatus.BIT_WORN, 0); return false; }
        if (w.depth >= controls.maxDepth()) { w.active = false; w.status = w.depth>=EarthProfile.RADIUS?WellStatus.EARTH_CENTER:controls.tier()==0&&column.reservoir().isEmpty()?WellStatus.DRY_WELL:WellStatus.DEPTH_LIMIT; return false; }
        double rate = controls.metresPerSecond() * controls.efficiency() * (1 - w.bitWear * .005) * (w.integrity / 100) / column.rockAt(w.depth).hardness();
        double next = Math.min(controls.maxDepth(), w.depth + rate);
        if (column.reservoir().isPresent() && w.depth < column.reservoir().get().topMetres() && next >= column.reservoir().get().topMetres()) {
            next = column.reservoir().get().topMetres(); w.active = false; w.status = WellStatus.RESERVOIR_FOUND;
        } else w.status = WellStatus.DRILLING;
        w.depth = next; w.pressure = column.pressureAt(next); w.temperature = column.temperatureAt(next);
        return true;
    }
    public static void fail(Borehole w, WellStatus status, double damage) {
        w.active = false; w.status = status; w.integrity = Math.max(0, w.integrity - damage);
    }
}
