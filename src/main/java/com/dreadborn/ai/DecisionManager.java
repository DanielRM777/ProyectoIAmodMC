package com.dreadborn.ai;

import net.minecraft.server.level.ServerPlayer;

public final class DecisionManager {
    private DecisionManager() {
    }

    public static BehaviorState getBehavior(ServerPlayer player) {
        return BehaviorEvaluator.evaluate(player, PlayerBehaviorTracker.getScore(player));
    }
}
