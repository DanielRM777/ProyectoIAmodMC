package com.dreadborn.ai;

import com.dreadborn.Config;
import net.minecraft.server.level.ServerPlayer;

public final class BehaviorEvaluator {
    private BehaviorEvaluator() {
    }

    public static BehaviorState evaluate(ServerPlayer player, int score) {
        if (score >= Config.ALLIED_SCORE_THRESHOLD.get()) return BehaviorState.ALLIED;
        if (score >= Config.FRIENDLY_SCORE_THRESHOLD.get()) return BehaviorState.FRIENDLY;
        if (score <= Config.HOSTILE_SCORE_THRESHOLD.get()) return BehaviorState.HOSTILE;
        return Config.DEFAULT_BEHAVIOR_MODE.get();
    }
}
