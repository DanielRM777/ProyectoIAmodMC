package com.dreadborn;

import net.neoforged.neoforge.common.ModConfigSpec;
import com.dreadborn.ai.BehaviorState;

// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Neo's config APIs
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<BehaviorState> DEFAULT_BEHAVIOR_MODE = BUILDER
            .comment("Default behavior mode for Dreadborn entities.")
            .defineEnum("defaultBehaviorMode", BehaviorState.NEUTRAL);

    public static final ModConfigSpec.IntValue ALLIED_SCORE_THRESHOLD = BUILDER
            .comment("Behavior score at which a player is considered allied.")
            .defineInRange("alliedScoreThreshold", 100, 1, 100);

    public static final ModConfigSpec.IntValue FRIENDLY_SCORE_THRESHOLD = BUILDER
            .comment("Behavior score at which a player is considered friendly.")
            .defineInRange("friendlyScoreThreshold", 70, 1, 99);

    public static final ModConfigSpec.IntValue HOSTILE_SCORE_THRESHOLD = BUILDER
            .comment("Behavior score at which a player is considered hostile.")
            .defineInRange("hostileScoreThreshold", -100, -100, -1);

    static final ModConfigSpec SPEC = BUILDER.build();
}
