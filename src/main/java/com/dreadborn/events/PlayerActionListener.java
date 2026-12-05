package com.dreadborn.events;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.dreadborn.Dreadborn;
import com.dreadborn.ai.PlayerAction;
import com.dreadborn.ai.PlayerBehaviorTracker;
import com.dreadborn.entity.DreadbornEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Dreadborn.MODID)
public final class PlayerActionListener {
    private static final ConcurrentHashMap<UUID, Set<PlayerAction>> JUDGED_ACTIONS = new ConcurrentHashMap<>();

    private PlayerActionListener() {
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player
                && !(event.getEntity() instanceof Enemy)) {
            PlayerBehaviorTracker.recordAction(player, PlayerAction.HARM);
            PlayerBehaviorTracker.recordBadAction(player, "lastimaste a " + event.getEntity().getName().getString());
            judgeOnce(player, PlayerAction.HARM,
                    "Foki: No estuvo bien que lastimaras a " + event.getEntity().getName().getString() + ".");
        }
    }

    @SubscribeEvent
    public static void onDreadbornHit(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getSource().getEntity() instanceof DreadbornEntity dreadborn
                && dreadborn.isHostileForm()
                && com.dreadborn.ai.DecisionManager.getBehavior(player) == com.dreadborn.ai.BehaviorState.HOSTILE
                && dreadborn.markFirstHostileHit(player)) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0), dreadborn);
            spawnConfusionMobs(player);
            dreadborn.hideAndPeekAt(player);
            player.sendSystemMessage(Component.literal("Dreadborn: Recuerdo lo que hiciste: "
                    + PlayerBehaviorTracker.getBadActionSummary(player) + ". Ahora pagarás por ello."));
        }
    }

    private static void spawnConfusionMobs(ServerPlayer player) {
        for (int index = 0; index < 3; index++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
            int distance = 6 + player.getRandom().nextInt(5);
            int x = player.blockPosition().getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = player.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos spawnPosition = player.serverLevel().getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, player.blockPosition().getY(), z));
            EntityType.ZOMBIE.spawn(player.serverLevel(), spawnPosition, MobSpawnType.MOB_SUMMONED);
        }
    }

    @SubscribeEvent
    public static void onAnimalFed(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() == InteractionHand.MAIN_HAND
                && event.getEntity() instanceof ServerPlayer player
                && event.getTarget() instanceof DreadbornEntity dreadborn
                && player.isCrouching() && event.getItemStack().isEmpty()
                && com.dreadborn.ai.DecisionManager.getBehavior(player) == com.dreadborn.ai.BehaviorState.ALLIED) {
            dreadborn.toggleStayMode();
            player.sendSystemMessage(Component.literal(dreadborn.isStayMode()
                    ? "Foki se quedará en esta zona y volverá aquí después de ayudarte."
                    : "Foki volverá a seguirte."));
            event.setCanceled(true);
            return;
        }
        if (event.getHand() == InteractionHand.MAIN_HAND
                && event.getEntity() instanceof ServerPlayer player
                && event.getTarget() instanceof DreadbornEntity dreadborn
                && dreadborn.equipFromPlayer(player, event.getItemStack())) {
            event.setCanceled(true);
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof Animal animal)
                || !animal.isFood(event.getItemStack())) return;

        PlayerBehaviorTracker.recordAction(player, PlayerAction.FEED_ANIMAL);
        judgeOnce(player, PlayerAction.FEED_ANIMAL,
                "Foki: Qué bueno que cuidaste a " + animal.getName().getString() + ".");
    }

    @SubscribeEvent
    public static void onMonsterDefeated(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Monster monster)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;

        boolean nearVillager = !monster.level().getEntitiesOfClass(Villager.class,
                monster.getBoundingBox().inflate(16.0)).isEmpty();
        PlayerAction action = nearVillager ? PlayerAction.DEFEND_VILLAGE : PlayerAction.DEFEAT_HOSTILE;
        PlayerBehaviorTracker.recordAction(player, action);
        judgeOnce(player, action, nearVillager
                ? "Foki: Gracias por proteger la aldea de " + monster.getName().getString() + "."
                : "Foki: Derrotaste a " + monster.getName().getString() + ".");
    }

    @SubscribeEvent
    public static void onPeacefulMobKilled(LivingDeathEvent event) {
        if (event.getEntity() instanceof Enemy
                || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        PlayerBehaviorTracker.recordAction(player, PlayerAction.HARM);
        PlayerBehaviorTracker.recordBadAction(player, "mataste a " + event.getEntity().getName().getString());
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerBehaviorTracker.clear(player);
            JUDGED_ACTIONS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (DreadbornEntity dreadborn : player.level().getEntitiesOfClass(DreadbornEntity.class,
                player.getBoundingBox().inflate(32.0), DreadbornEntity::hasGreetedPlayer)) {
            player.sendSystemMessage(Component.literal("Foki: ¡Qué bueno que volviste al mundo!"));
            break;
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof DreadbornEntity dreadborn) {
            dreadborn.addBarPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onStopTracking(PlayerEvent.StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof DreadbornEntity dreadborn) {
            dreadborn.removeBarPlayer(player);
        }
    }

    private static void judgeOnce(ServerPlayer player, PlayerAction action, String message) {
        Set<PlayerAction> actions = JUDGED_ACTIONS.computeIfAbsent(player.getUUID(), uuid -> ConcurrentHashMap.newKeySet());
        if (actions.add(action)) player.sendSystemMessage(Component.literal(message));
    }
}
