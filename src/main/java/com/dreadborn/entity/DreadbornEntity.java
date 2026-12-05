package com.dreadborn.entity;

import com.dreadborn.ai.BehaviorState;
import com.dreadborn.ai.DecisionManager;
import com.dreadborn.ai.ApproachAndGreetGoal;
import com.dreadborn.ai.FollowAlliedPlayerGoal;
import com.dreadborn.ai.PlayerBehaviorTracker;
import com.dreadborn.ai.WarningPlayerGoal;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.core.particles.ParticleTypes;
import com.dreadborn.events.ItemRequestManager;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.Level;

public class DreadbornEntity extends PathfinderMob {
    private static final String GREETED_TAG = "FokiGreetedPlayer";
    private boolean greetedPlayer;
    private boolean stayMode;
    private BlockPos stayPosition;
    private final Set<UUID> firstHostileHits = ConcurrentHashMap.newKeySet();
    private boolean hostileWeaponsDropped;
    private int stalkTeleportCooldown;
    private int arrowDodgeCooldown;
    private int confusionSoundCooldown;
    private int hostileTransformationTicks = -1;
    private boolean hostileForm;
    private int peekTicks;
    private UUID peekPlayerId;
    private final ServerBossEvent relationshipBar = new ServerBossEvent(
            Component.literal("Dreadborn | Relación: 0"), BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS);

    public DreadbornEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        setCustomName(Component.literal("Foki"));
        setCustomNameVisible(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new WarningPlayerGoal(this));
        this.goalSelector.addGoal(2, new ApproachAndGreetGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(4, new FollowAlliedPlayerGoal(this, 1.0, 24.0));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !stayMode && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !stayMode && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, ServerPlayer.class, 12.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, ServerPlayer.class, 10, true, false,
                player -> player instanceof ServerPlayer serverPlayer
                        && hostileForm && !isPeeking() && DecisionManager.getBehavior(serverPlayer) == BehaviorState.HOSTILE));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<Monster>(this, Monster.class, 10, true, false,
                monster -> monster instanceof Mob mob && mob.getTarget() instanceof ServerPlayer player
                        && DecisionManager.getBehavior(player) == BehaviorState.ALLIED));
    }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            if (peekTicks > 0) {
                peekTicks--;
                getNavigation().stop();
                if (peekPlayerId != null && level() instanceof ServerLevel serverLevel) {
                    Player watchedPlayer = serverLevel.getPlayerByUUID(peekPlayerId);
                    if (watchedPlayer instanceof ServerPlayer serverPlayer) {
                        getLookControl().setLookAt(serverPlayer, 10.0F, getMaxHeadXRot());
                    }
                }
            }
            updateHostileForm();
            if (stayMode && stayPosition != null
                    && distanceToSqr(stayPosition.getX() + 0.5, stayPosition.getY(), stayPosition.getZ() + 0.5) > 144.0) {
                getNavigation().moveTo(stayPosition.getX() + 0.5, stayPosition.getY(), stayPosition.getZ() + 0.5, 1.0);
            }
            Player closestPlayer = level().getNearestPlayer(this, 32.0);
            if (closestPlayer instanceof ServerPlayer nearestPlayer) {
                int score = PlayerBehaviorTracker.getScore(nearestPlayer);
                boolean hostile = hostileForm;
                String displayName = hostile ? "Dreadborn" : "Foki";
                double damage = hostile ? 24.0 : 7.0;
                if (getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() != damage) {
                    getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
                }
                if (!displayName.equals(getCustomName().getString())) {
                    setCustomName(Component.literal(displayName));
                }
                relationshipBar.setName(Component.literal(displayName + " | Relación: " + score
                        + " | " + getRelationshipLabel(DecisionManager.getBehavior(nearestPlayer))));
                relationshipBar.setProgress((score + 100) / 200.0F);
                if (DecisionManager.getBehavior(nearestPlayer) == BehaviorState.ALLIED
                        && distanceToSqr(nearestPlayer) <= 16.0
                        && tickCount % 1200 == 0) {
                    ItemRequestManager.askForHelp(nearestPlayer);
                }
            }
            stalkTeleportCooldown = Math.max(0, stalkTeleportCooldown - 1);
            tryStalkTeleport();
            arrowDodgeCooldown = Math.max(0, arrowDodgeCooldown - 1);
            tryDodgeArrow();
            confusionSoundCooldown = Math.max(0, confusionSoundCooldown - 1);
            playConfusingSound();
        }
        super.tick();
    }

    private void updateHostileForm() {
        Player closest = level().getNearestPlayer(this, 128.0);
        boolean scoreReachedHostile = closest instanceof ServerPlayer player
                && DecisionManager.getBehavior(player) == BehaviorState.HOSTILE;
        if (scoreReachedHostile && !hostileForm && hostileTransformationTicks < 0) hostileTransformationTicks = 200;
        if (hostileTransformationTicks >= 0 && !hostileForm) {
            createSmokeAura();
            if (--hostileTransformationTicks == 0) finishHostileTransformation();
        }
        boolean hostile = hostileForm;
        double maxHealth = hostile ? 100.0 : 40.0;
        double damage = hostile && closest instanceof ServerPlayer player
                && firstHostileHits.contains(player.getUUID()) ? 6.0 : hostile ? 1.0 : 7.0;
        if (getAttribute(Attributes.MAX_HEALTH).getBaseValue() != maxHealth) {
            double previousMax = getMaxHealth();
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
            if (hostile) setHealth((float) Math.min(maxHealth, getHealth() + maxHealth - previousMax));
            else setHealth((float) Math.min(getHealth(), maxHealth));
        }
        if (getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() != damage) {
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        }
        if (hostile && !hostileWeaponsDropped) {
            dropHeldEquipment(EquipmentSlot.MAINHAND);
            dropHeldEquipment(EquipmentSlot.OFFHAND);
            hostileWeaponsDropped = true;
        } else if (!hostile) {
            hostileWeaponsDropped = false;
        }
    }

    private void createSmokeAura() {
        if (level() instanceof ServerLevel serverLevel) {
            for (int index = 0; index < 4; index++) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                double radius = 0.6 + random.nextDouble();
                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                        getX() + Math.cos(angle) * radius, getY() + random.nextDouble() * getBbHeight(),
                        getZ() + Math.sin(angle) * radius, 1, 0.0, 0.03, 0.0, 0.01);
            }
        }
    }

    private void finishHostileTransformation() {
        hostileForm = true;
        hostileTransformationTicks = -1;
        setCustomName(Component.literal("Dreadborn"));
        if (level() instanceof ServerLevel serverLevel) {
            LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(serverLevel);
            if (lightning != null) {
                lightning.moveTo(getX(), getY(), getZ());
                lightning.setVisualOnly(true);
                serverLevel.addFreshEntity(lightning);
            }
        }
    }

    public boolean isHostileForm() {
        return hostileForm;
    }

    public boolean isPeeking() {
        return peekTicks > 0;
    }

    public void hideAndPeekAt(ServerPlayer player) {
        BlockPos playerPosition = player.blockPosition();
        for (int radius = 2; radius <= 6; radius++) {
            for (int offsetX = -radius; offsetX <= radius; offsetX++) {
                for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
                    if (Math.max(Math.abs(offsetX), Math.abs(offsetZ)) != radius) continue;
                    for (int height = 0; height <= 2; height++) {
                        BlockPos cover = playerPosition.offset(offsetX, height, offsetZ);
                        if (!level().getBlockState(cover).isSolidRender(level(), cover)) continue;
                        double length = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
                        double directionX = offsetX / length;
                        double directionZ = offsetZ / length;
                        double perchX = cover.getX() + 0.5 + directionX + directionZ * 0.35;
                        double perchZ = cover.getZ() + 0.5 + directionZ - directionX * 0.35;
                        BlockPos ground = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                BlockPos.containing(perchX, player.getY(), perchZ));
                        double perchY = ground.getY();
                        if (level().noCollision(this, getBoundingBox().move(perchX - getX(), perchY - getY(), perchZ - getZ()))) {
                            teleportTo(perchX, perchY, perchZ);
                            setTarget(null);
                            getNavigation().stop();
                            peekPlayerId = player.getUUID();
                            peekTicks = 100;
                            return;
                        }
                    }
                }
            }
        }
        peekPlayerId = player.getUUID();
        peekTicks = 100;
        setTarget(null);
    }

    private void dropHeldEquipment(EquipmentSlot slot) {
        ItemStack held = getItemBySlot(slot);
        if (!held.isEmpty()) {
            spawnAtLocation(held.copy());
            setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private void tryStalkTeleport() {
        if (stalkTeleportCooldown > 0) return;
        Player closest = level().getNearestPlayer(this, 128.0);
        if (!(closest instanceof ServerPlayer player)
                || !hostileForm || DecisionManager.getBehavior(player) != BehaviorState.HOSTILE
                || distanceToSqr(player) < 24.0 * 24.0) return;

        stalkTeleportCooldown = 100;
        if (teleportToTreePerch(player)) return;
        for (int attempt = 0; attempt < 8; attempt++) {
            int offsetX = random.nextInt(17) - 8;
            int offsetZ = random.nextInt(17) - 8;
            if (offsetX * offsetX + offsetZ * offsetZ < 25) continue;
            BlockPos ground = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    player.blockPosition().offset(offsetX, 0, offsetZ));
            double x = ground.getX() + 0.5;
            double y = ground.getY();
            double z = ground.getZ() + 0.5;
            if (level().noCollision(this, getBoundingBox().move(x - getX(), y - getY(), z - getZ()))) {
                teleportTo(x, y, z);
                getNavigation().stop();
                return;
            }
        }
    }

    private boolean teleportToTreePerch(ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos bestPerch = null;
        int highestY = origin.getY();
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                for (int y = 2; y <= 14; y++) {
                    BlockPos leaf = origin.offset(x, y, z);
                    if (!level().getBlockState(leaf).is(BlockTags.LEAVES) || leaf.getY() <= highestY) continue;
                    BlockPos perch = leaf.above();
                    double targetX = perch.getX() + 0.5;
                    double targetY = perch.getY();
                    double targetZ = perch.getZ() + 0.5;
                    if (level().noCollision(this, getBoundingBox().move(targetX - getX(), targetY - getY(), targetZ - getZ()))) {
                        bestPerch = perch.immutable();
                        highestY = leaf.getY();
                    }
                }
            }
        }
        if (bestPerch == null) return false;
        teleportTo(bestPerch.getX() + 0.5, bestPerch.getY(), bestPerch.getZ() + 0.5);
        getNavigation().stop();
        return true;
    }

    private void playConfusingSound() {
        if (confusionSoundCooldown > 0) return;
        Player closest = level().getNearestPlayer(this, 48.0);
        if (!(closest instanceof ServerPlayer player)
                || !hostileForm || DecisionManager.getBehavior(player) != BehaviorState.HOSTILE) return;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double radius = 7.0 + random.nextDouble() * 7.0;
        double soundX = player.getX() + Math.cos(angle) * radius;
        double soundY = player.getY() + 0.5;
        double soundZ = player.getZ() + Math.sin(angle) * radius;
        level().playSound(null, soundX, soundY, soundZ, SoundEvents.ZOMBIE_AMBIENT,
                SoundSource.HOSTILE, 0.8F, 0.7F + random.nextFloat() * 0.6F);
        confusionSoundCooldown = 180;
    }

    private void tryDodgeArrow() {
        if (arrowDodgeCooldown > 0) return;
        Player closest = level().getNearestPlayer(this, 128.0);
        if (!(closest instanceof ServerPlayer player)
                || !hostileForm || DecisionManager.getBehavior(player) != BehaviorState.HOSTILE) return;

        for (AbstractArrow arrow : level().getEntitiesOfClass(AbstractArrow.class, getBoundingBox().inflate(5.0))) {
            double distance = distanceTo(arrow);
            if (distance > 4.0 || distance < 0.1) continue;
            net.minecraft.world.phys.Vec3 toMob = position().subtract(arrow.position()).normalize();
            if (arrow.getDeltaMovement().normalize().dot(toMob) < 0.85) continue;

            double sideX = -toMob.z * 2.0;
            double sideZ = toMob.x * 2.0;
            double direction = random.nextBoolean() ? 1.0 : -1.0;
            double dodgeX = getX() + sideX * direction;
            double dodgeZ = getZ() + sideZ * direction;
            if (level().noCollision(this, getBoundingBox().move(dodgeX - getX(), 0.0, dodgeZ - getZ()))) {
                teleportTo(dodgeX, getY(), dodgeZ);
                getNavigation().stop();
                arrowDodgeCooldown = 15;
                return;
            }
        }
    }

    public boolean hasGreetedPlayer() {
        return greetedPlayer;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(GREETED_TAG, greetedPlayer);
        tag.putBoolean("FokiHostileForm", hostileForm);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        greetedPlayer = tag.getBoolean(GREETED_TAG);
        hostileForm = tag.getBoolean("FokiHostileForm");
    }

    public void setGreetedPlayer(boolean greetedPlayer) {
        this.greetedPlayer = greetedPlayer;
    }

    public void addBarPlayer(ServerPlayer player) {
        relationshipBar.addPlayer(player);
    }

    public void removeBarPlayer(ServerPlayer player) {
        relationshipBar.removePlayer(player);
    }

    private String getRelationshipLabel(BehaviorState state) {
        return switch (state) {
            case ALLIED -> "Aliado";
            case FRIENDLY -> "Amigable";
            case HOSTILE -> "Hostil";
            case NEUTRAL -> "Neutral";
        };
    }

    public boolean equipFromPlayer(ServerPlayer player, ItemStack offered) {
        if (DecisionManager.getBehavior(player) != BehaviorState.ALLIED || offered.isEmpty()) return false;
        EquipmentSlot slot = getEquipmentSlotForItem(offered);
        if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST
                && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) return false;
        ItemStack previous = getItemBySlot(slot);
        ItemStack returnedItem = previous.copy();
        setItemSlot(slot, offered.copyWithCount(1));
        offered.shrink(1);
        if (!returnedItem.isEmpty()) {
            spawnAtLocation(returnedItem);
            player.sendSystemMessage(Component.literal("Foki: Gracias por el nuevo equipo. Te devuelvo el anterior."));
        } else {
            player.sendSystemMessage(Component.literal("Foki: Gracias por el equipo."));
        }
        return true;
    }

    public boolean isStayMode() {
        return stayMode;
    }

    public boolean markFirstHostileHit(ServerPlayer player) {
        return firstHostileHits.add(player.getUUID());
    }

    public void toggleStayMode() {
        stayMode = !stayMode;
        stayPosition = stayMode ? blockPosition() : null;
        getNavigation().stop();
    }
}
