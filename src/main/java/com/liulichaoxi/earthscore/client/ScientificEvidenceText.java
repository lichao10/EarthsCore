package com.liulichaoxi.earthscore.client;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

public final class ScientificEvidenceText {
    private static Component dimension(String id){if(id.equals(net.minecraft.world.level.Level.OVERWORLD.location().toString()))return Component.translatable("science.earths_core.dimension.surface");for(var layer:com.liulichaoxi.earthscore.world.DeepLayer.values())if(layer.dimension().location().toString().equals(id))return Component.translatable(layer.translationKey());return Component.literal(id);}
    public static Component describe(CompoundTag t){
        if(t.contains("type")&&t.contains("completed"))return Component.translatable("science.earths_core.public_result",Component.translatable("science.earths_core.type."+t.getString("type").toLowerCase(Locale.ROOT)),t.getLong("completed")/20);
        var out=Component.empty();String realm=t.getString("dimension");if(!realm.isBlank())out.append(dimension(realm)).append(" · "+t.getInt("x")+" / "+t.getInt("z"));
        if(t.contains("workKind")){out.append("\n").append(Component.translatable("work.earths_core.kind."+t.getString("workKind")));if(t.hasUUID("well"))out.append("\n").append(Component.translatable("work.earths_core.well",t.getUUID("well").toString().substring(0,8)));if(t.contains("completionDepth"))out.append("\n").append(Component.translatable("work.earths_core.completion_totals",t.getInt("completionDepth"),String.format(Locale.ROOT,"%.1f",t.getDouble("completionCasingDepth")),t.getInt("completionPipeDepth"),t.getInt("completionIntegrity")));if(t.contains("controlledMetres"))out.append("\n").append(Component.translatable("work.earths_core.control_totals",String.format(Locale.ROOT,"%.1f",t.getDouble("controlledMetres")),t.getLong("controlledCycles"),t.getLong("paidFE"),t.getLong("waterMb")));if(t.contains("producedMb"))out.append("\n").append(Component.translatable("work.earths_core.production_totals",t.getLong("producedMb"),t.getLong("paidFE")));if(t.contains("feedMb"))out.append("\n").append(Component.translatable("work.earths_core.separation_totals",t.getLong("feedMb"),t.getLong("oilMb"),t.getLong("gasMb"),t.getLong("formationWaterMb"),t.getLong("paidFE")));if(t.contains("generatedFE"))out.append("\n").append(Component.translatable("work.earths_core.generation_totals",t.getLong("generatedFE")));}
        if(t.contains("rock"))out.append("\n").append(Component.translatable("geology.earths_core.rock."+t.getString("rock").toLowerCase(Locale.ROOT)));
        if(t.contains("depth"))out.append(" · "+String.format(Locale.ROOT,"%.1f km",t.getInt("depth")/1000.0));
        if(t.contains("source")&&!t.contains("method"))out.append("\n").append(Component.translatable("sample.earths_core.source."+t.getString("source")));
        if(t.hasUUID("robot")&&t.hasUUID("task"))out.append("\n").append(Component.translatable("science.earths_core.robot_identity",t.getUUID("robot").toString().substring(0,8),t.getUUID("task").toString().substring(0,8),t.getInt("y")));
        if(t.contains("laboratory")){var p=BlockPos.of(t.getLong("laboratory"));out.append("\n").append(Component.translatable("science.earths_core.lab_location",t.getString("laboratoryDimension"),p.getX(),p.getY(),p.getZ()));}
        if(t.contains("recipe"))out.append("\n").append(Component.translatable("science.earths_core.goal."+(t.getString("recipe").endsWith("hpht_phase_ceramic")?"phase_material_experiment":"core_shield_experiment"))).append(" · "+t.getInt("temperature")+" °C / "+t.getInt("pressure")+" MPa");
        if(t.contains("receivedAt"))out.append("\n").append(Component.translatable("science.earths_core.received_time",t.getLong("receivedAt")/20));
        if(t.contains("time"))out.append("\n").append(Component.translatable("science.earths_core.recorded_time",t.getLong("time")/20));
        if(t.contains("electrical"))out.append("\n").append(Component.translatable("science.earths_core.energy_totals",t.getLong("producedWater"),t.getLong("exchangedWater"),t.getLong("electrical"),t.getLong("condensedWater")));
        if(t.contains("method"))out.append("\n").append(Component.translatable("survey.earths_core.method."+t.getString("method").toLowerCase(Locale.ROOT))).append(" · "+t.getInt("confidence")+"%");
        if(t.contains("method"))out.append("\n").append(Component.translatable("science.earths_core.survey_footprint",t.getInt("minX"),t.getInt("maxX"),t.getInt("minZ"),t.getInt("maxZ"),t.getInt("minDepth"),t.getInt("maxDepth")));
        if(com.liulichaoxi.earthscore.telemetry.CoreMagneticField.observation(t).isPresent())out.append("\n").append(MagneticFieldText.describe(t));
        return out;
    }
    private ScientificEvidenceText(){}
}
