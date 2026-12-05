package com.dreadborn.ai;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Tracks player behavior scores for the current server session. */
public final class PlayerBehaviorTracker {
    private static final int MIN_SCORE = -100;
    private static final int MAX_SCORE = 100;
    private static final ConcurrentMap<UUID, Integer> SCORES = new ConcurrentHashMap<>();
    private static final ConcurrentMap<UUID, List<String>> BAD_ACTIONS = new ConcurrentHashMap<>();

    private PlayerBehaviorTracker() {}

    public static int getScore(ServerPlayer player) {
        return SCORES.getOrDefault(player.getUUID(), 0);
    }

    public static void recordAction(ServerPlayer player, PlayerAction action) {
        SCORES.compute(player.getUUID(), (id, score) -> Math.clamp((score == null ? 0 : score) + action.getScoreChange(), MIN_SCORE, MAX_SCORE));
    }

    public static void clear(ServerPlayer player) {
        SCORES.remove(player.getUUID());
        BAD_ACTIONS.remove(player.getUUID());
    }

    public static void recordBadAction(ServerPlayer player, String description) {
        BAD_ACTIONS.compute(player.getUUID(), (id, actions) -> {
            java.util.ArrayList<String> updated = new java.util.ArrayList<>(actions == null ? List.of() : actions);
            if (!updated.contains(description)) updated.add(description);
            if (updated.size() > 5) updated.remove(0);
            return List.copyOf(updated);
        });
    }

    public static String getBadActionSummary(ServerPlayer player) {
        List<String> actions = BAD_ACTIONS.getOrDefault(player.getUUID(), List.of());
        return actions.isEmpty() ? "No tengo acciones malas tuyas registradas." : String.join(", ", actions);
    }
}
