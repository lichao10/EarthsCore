package com.liulichaoxi.earthscore.mining;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.survey.SampleProvenance;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Deterministic virtual ore lenses; only ore already extracted is written to the world. */
public final class MineralExtractionData extends SavedData {
    private final Map<String, Integer> extracted = new HashMap<>();

    public record Vein(String id, ItemStack product, int capacity) {}

    public static MineralExtractionData get(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(
                        new Factory<>(MineralExtractionData::new, MineralExtractionData::load),
                        "earths_core_mineral_extraction");
    }

    public static Optional<Vein> vein(ServerLevel level, int x, int z, RockType rock) {
        String[] products =
                switch (rock) {
                    case SANDSTONE -> new String[] {"copper", "bauxite"};
                    case SHALE -> new String[] {"coal"};
                    case LIMESTONE -> new String[] {"galena", "sphalerite"};
                    case GRANITE -> new String[] {"cassiterite", "wolframite", "molybdenite"};
                    case BASALT, GABBRO -> new String[] {"iron", "pentlandite", "chromite"};
                    case GNEISS, SCHIST, GRANULITE ->
                            new String[] {"iron", "cassiterite", "molybdenite"};
                    case ECLOGITE -> new String[] {"pentlandite", "chromite"};
                    default -> new String[] {};
                };
        if (products.length == 0) return Optional.empty();
        var geology = GeologySavedData.get(level);
        int cx = Math.floorDiv(x, 128), cz = Math.floorDiv(z, 128);
        String id =
                "v1:"
                        + geology.generationVersion()
                        + ":"
                        + geology.deepCrustVersion()
                        + ":"
                        + cx
                        + ":"
                        + cz
                        + ":"
                        + rock.id();
        var random =
                new Random(
                        level.getSeed()
                                ^ ((long) cx * 341873128712L)
                                ^ ((long) cz * 132897987541L)
                                ^ ((long) rock.id().hashCode() * 31)
                                ^ geology.generationVersion()
                                ^ ((long) geology.deepCrustVersion() << 32));
        String product = products[random.nextInt(products.length)];
        Item item =
                switch (product) {
                    case "coal" -> Items.COAL;
                    case "iron" -> Items.RAW_IRON;
                    case "copper" -> Items.RAW_COPPER;
                    default ->
                            ModContent.MINERALS.stream()
                                    .filter(m -> m.ore().equals(product))
                                    .findFirst()
                                    .orElseThrow()
                                    .raw()
                                    .get();
                };
        return Optional.of(new Vein(id, new ItemStack(item), 512 + random.nextInt(257)));
    }

    /**
     * Print a prospect on the finished report. Extraction always rechecks the live well and ledger.
     */
    public static void describeTarget(ServerLevel laboratory, ItemStack report) {
        var origin = SampleProvenance.origin(report).orElse(null);
        if (origin == null
                || !origin.source().equals("borehole")
                || origin.well() == null
                || origin.depth() < 250
                || !origin.dimension().equals(Level.OVERWORLD.location())) return;
        var source = laboratory.getServer().overworld();
        var data = GeologySavedData.get(source);
        if (data.generationVersion() != origin.generationVersion()
                || data.deepCrustVersion() != origin.deepCrustVersion()) return;
        var well = data.existingWell(origin.x(), origin.z()).orElse(null);
        if (well == null
                || !well.id.equals(origin.well())
                || Math.round(well.depth) < origin.depth()) return;
        if (origin.depth()
                >= data.column(source.getSeed(), origin.x(), origin.z())
                        .province()
                        .mohoDepthMetres()) return;
        vein(source, origin.x(), origin.z(), origin.rock())
                .ifPresent(
                        target -> {
                            var line =
                                    Component.translatable(
                                            "tooltip.earths_core.miner_target",
                                            target.product().getHoverName());
                            report.set(DataComponents.LORE, new ItemLore(List.of(line)));
                        });
    }

    public int remaining(Vein vein) {
        return Math.max(0, vein.capacity - extracted.getOrDefault(vein.id, 0));
    }

    public boolean extract(Vein vein) {
        if (remaining(vein) == 0) return false;
        extracted.merge(vein.id, 1, Integer::sum);
        setDirty();
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        var list = new ListTag();
        extracted.forEach(
                (id, amount) -> {
                    var row = new CompoundTag();
                    row.putString("vein", id);
                    row.putInt("extracted", amount);
                    list.add(row);
                });
        tag.put("extracted", list);
        return tag;
    }

    private static MineralExtractionData load(CompoundTag tag, HolderLookup.Provider lookup) {
        var data = new MineralExtractionData();
        for (var value : tag.getList("extracted", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) value;
            data.extracted.put(row.getString("vein"), Math.max(0, row.getInt("extracted")));
        }
        return data;
    }
}
