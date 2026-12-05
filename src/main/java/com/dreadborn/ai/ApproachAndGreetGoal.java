package com.dreadborn.ai;

import java.util.EnumSet;

import com.dreadborn.entity.DreadbornEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.Goal;

public final class ApproachAndGreetGoal extends Goal {
    private final DreadbornEntity mob;
    private ServerPlayer player;

    public ApproachAndGreetGoal(DreadbornEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.hasGreetedPlayer()) return false;
        Player nearestPlayer = mob.level().getNearestPlayer(mob, 32.0);
        player = nearestPlayer instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        return player != null && player.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.hasGreetedPlayer() && player != null && player.isAlive()
                && mob.distanceToSqr(player) <= 32.0 * 32.0;
    }

    @Override
    public void tick() {
        if (player == null) return;
        mob.getLookControl().setLookAt(player, 10.0F, mob.getMaxHeadXRot());
        if (mob.distanceToSqr(player) > 2.25) {
            mob.getNavigation().moveTo(player, 1.0);
        } else {
            mob.getNavigation().stop();
            player.sendSystemMessage(Component.literal("Hola pana, me llamo Foki un gusto conocerte."));
            mob.setGreetedPlayer(true);
        }
    }

    @Override
    public void stop() {
        if (!mob.hasGreetedPlayer()) player = null;
    }
}
