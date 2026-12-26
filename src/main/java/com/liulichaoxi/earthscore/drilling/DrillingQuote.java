package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.geology.GeologicalColumn;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.world.item.ItemStack;

/** Same next-step calculation for execution and inspection; never spends or installs anything. */
public record DrillingQuote(int ceiling,double speed,double predictedDepth,boolean reservoirContact,boolean sampleDue,int pipeLength,int pipeItems){
    public static DrillingQuote of(Borehole w,GeologicalColumn column,ItemStack bit){
        var tech=DrillingTechnology.of(bit);double wear=100.0*bit.getDamageValue()/bit.getMaxDamage();
        int ceiling=Math.min(tech.depthLimit(column),Config.EXPLORATION_LIMIT.get());if(w.targetDepth>0)ceiling=Math.min(ceiling,w.targetDepth);
        double speed=Config.DRILL_RATE.get()*DrillingProfile.of(w).rateFactor()*tech.speedFactor();
        double prediction=Math.min(ceiling,w.depth+speed*(bit.is(ModContent.CARBIDE_BIT)?1.6:1)*(1-wear*.005)*(w.integrity/100)/column.rockAt(w.depth).hardness());
        boolean contact=column.reservoir().isPresent()&&w.depth<column.reservoir().get().topMetres()&&prediction>=column.reservoir().get().topMetres();if(contact)prediction=column.reservoir().get().topMetres();
        boolean sample=contact||w.depth==0||(int)(w.depth/tech.sampleInterval())!=(int)(prediction/tech.sampleInterval())||column.rockAt(w.depth)!=column.rockAt(prediction);
        int length=switch(tech.tier()){case 0->500;case 1->5000;case 2->50000;default->250000;};
        return new DrillingQuote(ceiling,speed,prediction,contact,sample,length,prediction>w.drillPipeDepth?(int)Math.ceil((prediction-w.drillPipeDepth)/length):0);
    }
}
