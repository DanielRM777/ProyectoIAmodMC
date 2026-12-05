package com.dreadborn.ai;

import java.util.EnumSet;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

public final class WarningPlayerGoal extends Goal {
    private final Mob mob;
    private ServerPlayer target;
    private int messageCooldown;

    public WarningPlayerGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        target = mob.level().getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(32.0),
                        player -> PlayerBehaviorTracker.getScore(player) <= -70
                                && PlayerBehaviorTracker.getScore(player) > -100)
                .stream()
                .min((first, second) -> Double.compare(mob.distanceToSqr(first), mob.distanceToSqr(second)))
                .orElse(null);
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive()
                && PlayerBehaviorTracker.getScore(target) <= -70
                && PlayerBehaviorTracker.getScore(target) > -100
                && mob.distanceToSqr(target) <= 32.0 * 32.0;
    }

    @Override
    public void tick() {
        if (target == null) return;
        mob.getLookControl().setLookAt(target, 10.0F, mob.getMaxHeadXRot());
        if (mob.distanceToSqr(target) > 2.25) mob.getNavigation().moveTo(target, 1.0);
        else mob.getNavigation().stop();
        if (messageCooldown-- <= 0) {
            target.sendSystemMessage(Component.literal("Foki: Por favor, no seas malo conmigo."));
            messageCooldown = 200;
        }
    }

    @Override
    public void stop() {
        target = null;
        mob.getNavigation().stop();
    }
}
