package com.liulichaoxi.earthscore.geology;

import static com.liulichaoxi.earthscore.geology.GeologySavedData.siteKey;
import static com.liulichaoxi.earthscore.geology.GeologySavedData.surveyKey;

import com.liulichaoxi.earthscore.survey.SampleProvenance;
import com.liulichaoxi.earthscore.survey.SurveyEvidence;

import net.minecraft.nbt.*;

import java.util.*;

final class SurveyEvidenceLedger {
    private final Map<Long, Map<Integer, SurveyEvidence>> surveyEvidence = new HashMap<>();
    private final Map<Long, Set<RockType>> analyzedCells = new HashMap<>();
    private final Map<UUID, Set<RockType>> analyzedWells = new HashMap<>();

    List<SurveyEvidence> evidence(int x, int z) {
        return surveyEvidence.getOrDefault(surveyKey(x, z), Map.of()).values().stream()
                .sorted(Comparator.comparingInt(SurveyEvidence::slot))
                .toList();
    }

    boolean recordEvidence(SurveyEvidence value) {
        long key = siteKey(value.cellX(), value.cellZ());
        var map = surveyEvidence.computeIfAbsent(key, k -> new HashMap<>());
        var old = map.get(value.slot());
        if (old == null || old.confidence() <= value.confidence()) {
            map.put(value.slot(), value);
            return true;
        }
        return false;
    }

    int evidenceMask(int x, int z) {
        int mask = 0;
        for (var e : evidence(x, z)) mask |= 1 << e.method().ordinal();
        return mask;
    }

    Set<RockType> analyzedCell(int x, int z) {
        return Set.copyOf(analyzedCells.getOrDefault(surveyKey(x, z), Set.of()));
    }

    Set<RockType> analyzedWell(UUID id) {
        return Set.copyOf(analyzedWells.getOrDefault(id, Set.of()));
    }

    void recordAnalysis(SampleProvenance.Origin origin) {
        analyzedCells
                .computeIfAbsent(
                        surveyKey(origin.x(), origin.z()), key -> EnumSet.noneOf(RockType.class))
                .add(origin.rock());
        if (origin.well() != null)
            analyzedWells
                    .computeIfAbsent(origin.well(), key -> EnumSet.noneOf(RockType.class))
                    .add(origin.rock());
    }

    void save(CompoundTag tag) {
        ListTag measured = new ListTag();
        surveyEvidence.values().forEach(map -> map.values().forEach(e -> measured.add(e.save())));
        tag.put("surveyEvidence", measured);
        ListTag labs = new ListTag();
        analyzedCells.forEach(
                (cell, rocks) -> {
                    var t = new CompoundTag();
                    t.putLong("cell", cell);
                    ListTag list = new ListTag();
                    rocks.forEach(r -> list.add(StringTag.valueOf(r.name())));
                    t.put("rocks", list);
                    labs.add(t);
                });
        tag.put("analyzedCells", labs);
        ListTag wellLabs = new ListTag();
        analyzedWells.forEach(
                (id, rocks) -> {
                    var t = new CompoundTag();
                    t.putUUID("well", id);
                    ListTag list = new ListTag();
                    rocks.forEach(r -> list.add(StringTag.valueOf(r.name())));
                    t.put("rocks", list);
                    wellLabs.add(t);
                });
        tag.put("analyzedWells", wellLabs);
    }

    void load(CompoundTag tag) {
        for (Tag value : tag.getList("surveyEvidence", Tag.TAG_COMPOUND))
            SurveyEvidence.load((CompoundTag) value)
                    .ifPresent(
                            e ->
                                    surveyEvidence
                                            .computeIfAbsent(
                                                    siteKey(e.cellX(), e.cellZ()),
                                                    key -> new HashMap<>())
                                            .put(e.slot(), e));
        for (Tag value : tag.getList("analyzedCells", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) value;
            var rocks = EnumSet.noneOf(RockType.class);
            for (Tag r : t.getList("rocks", Tag.TAG_STRING))
                try {
                    rocks.add(RockType.valueOf(r.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            analyzedCells.put(t.getLong("cell"), rocks);
        }
        for (Tag value : tag.getList("analyzedWells", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) value;
            if (!t.hasUUID("well")) continue;
            var rocks = EnumSet.noneOf(RockType.class);
            for (Tag r : t.getList("rocks", Tag.TAG_STRING))
                try {
                    rocks.add(RockType.valueOf(r.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            analyzedWells.put(t.getUUID("well"), rocks);
        }
    }
}
