package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.mining.CoreMinerRuntime;

import net.minecraft.nbt.CompoundTag;

/** Count completed operations, independent of output stack size and pipe pickup. */
public final class ProductionBatch {
    public static final int CHANGE = 76;
    public static final int LIMIT = CoreMinerRuntime.Field.STEP_FE.index() + 1;
    public static final int COMPLETED = LIMIT + 1;
    public static final int STEP_POWER = COMPLETED + 1;
    public static final int RESULT = STEP_POWER + 1;
    private int limit;
    private int completed;

    int limit() {
        return limit;
    }

    int completed() {
        return completed;
    }

    void cycle() {
        limit =
                switch (limit) {
                    case 0 -> 1;
                    case 1 -> 8;
                    case 8 -> 16;
                    case 16 -> 64;
                    default -> 0;
                };
        completed = 0;
    }

    boolean recordCompletion() {
        return limit > 0 && ++completed >= limit;
    }

    void restartIfComplete() {
        if (completed == limit) completed = 0;
    }

    void save(CompoundTag tag) {
        if (limit > 0) {
            tag.putInt("batchLimit", limit);
            tag.putInt("batchCompleted", completed);
        }
    }

    void load(CompoundTag tag) {
        limit = Math.clamp(tag.getInt("batchLimit"), 0, 64);
        completed = Math.clamp(tag.getInt("batchCompleted"), 0, limit);
    }
}
