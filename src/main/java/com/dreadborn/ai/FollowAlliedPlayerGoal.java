package com.dreadborn.ai;

import java.util.EnumSet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

public final class FollowAlliedPlayerGoal extends Goal {
    private final Mob mob;
    private final double speed;
    private final double followDistance;
    private ServerPlayer target;

    public FollowAlliedPlayerGoal(Mob mob, double speed, double followDistance) {
        this.mob = mob;
        this.speed = speed;
        this.followDistance = followDistance;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob instanceof com.dreadborn.entity.DreadbornEntity dreadborn && dreadborn.isStayMode()) return false;
        target = mob.level().getEntitiesOfClass(ServerPlayer.class,
                        mob.getBoundingBox().inflate(followDistance),
                        player -> player.isAlive() && DecisionManager.getBehavior(player) == BehaviorState.ALLIED)
                .stream()
                .min((first, second) -> Double.compare(mob.distanceToSqr(first), mob.distanceToSqr(second)))
                .orElse(null);
        return target != null && mob.distanceToSqr(target) > 4.0;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive()
                && DecisionManager.getBehavior(target) == BehaviorState.ALLIED
                && mob.distanceToSqr(target) > 4.0
                && mob.distanceToSqr(target) <= followDistance * followDistance;
    }

    @Override
    public void tick() {
        if (target != null) {
            mob.getLookControl().setLookAt(target, 10.0F, mob.getMaxHeadXRot());
            mob.getNavigation().moveTo(target, speed);
        }
    }

    @Override
    public void stop() {
        target = null;
        mob.getNavigation().stop();
    }
}
