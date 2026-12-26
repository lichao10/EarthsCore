package com.liulichaoxi.earthscore.materials;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.logging.LocatedAnalysisData;
import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.*;

/** Paid exact-source analysis is required only by explicitly marked new experiments. */
public final class PhaseExperiments {
    private PhaseExperiments(){}
    public static Optional<LocatedAnalysisData.Entry> analysis(MachineBlockEntity host,ItemStack sample){
        var root=sample.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!root.contains("earths_core_analysis",Tag.TAG_COMPOUND))return Optional.empty();
        var origin=SampleProvenance.origin(sample);if(origin.isEmpty())return Optional.empty();var o=origin.get();
        if(root.getCompound("earths_core_analysis").getInt("generationVersion")!=o.generationVersion())return Optional.empty();
        if(o.rock()!=RockType.RINGWOODITE||!sample.is(ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get()))return Optional.empty();
        var source=host.serverLevel().getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,o.dimension()));
        if(source==null||GeologySavedData.get(source).generationVersion()!=o.generationVersion())return Optional.empty();
        return LocatedAnalysisData.get(host.serverLevel()).forSample(sample).filter(LocatedAnalysisData.Entry::supported);
    }
    /** Synthetic output carries an experiment receipt, never a field-sample or analysis tag. */
    public static ItemStack result(MachineBlockEntity host,ProcessingRecipe recipe,LocatedAnalysisData.Entry evidence,ItemStack input){
        var out=recipe.result().copy();var receipt=new CompoundTag();receipt.putInt("version",1);
        receipt.putUUID("analysis",evidence.id());receipt.put("source",input.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("earths_core_analysis").copy());
        receipt.putString("laboratoryDimension",host.serverLevel().dimension().location().toString());receipt.putLong("laboratory",host.getBlockPos().asLong());
        receipt.putInt("temperature",host.labTemperature());receipt.putInt("pressure",host.labPressure());
        receipt.putInt("cycles",recipe.time());receipt.putInt("energyPerCycle",MachineBlockEntity.powerCost(recipe.energy()));
        var root=out.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();root.put("earths_core_experiment",receipt);out.set(DataComponents.CUSTOM_DATA,CustomData.of(root));return out;
    }
}
