package com.dreadborn.events;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.dreadborn.Dreadborn;
import com.dreadborn.ai.BehaviorState;
import com.dreadborn.ai.DecisionManager;
import com.dreadborn.entity.DreadbornEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;

@EventBusSubscriber(modid = Dreadborn.MODID)
public final class ItemRequestManager {
    private static final Map<UUID, Long> PENDING_PLAYERS = new ConcurrentHashMap<>();

    private ItemRequestManager() {
    }

    public static void askForHelp(ServerPlayer player) {
        PENDING_PLAYERS.put(player.getUUID(), player.serverLevel().getGameTime() + 1200);
        player.sendSystemMessage(Component.literal("Foki: Necesito ayudarte. Escribe el ID del objeto que necesitas, por ejemplo minecraft:torch."));
    }

    @SubscribeEvent
    public static void onChatMessage(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        Long expiry = PENDING_PLAYERS.remove(player.getUUID());
        if (expiry == null) return;
        event.setCanceled(true);
        if (player.serverLevel().getGameTime() > expiry) {
            player.sendSystemMessage(Component.literal("Foki: Ya pasó mucho tiempo; vuelve a acercarte si necesitas algo."));
            return;
        }

        boolean nearbyAlly = !player.level().getEntitiesOfClass(DreadbornEntity.class,
                player.getBoundingBox().inflate(8.0), mob -> DecisionManager.getBehavior(player) == BehaviorState.ALLIED).isEmpty();
        if (!nearbyAlly) {
            player.sendSystemMessage(Component.literal("Foki: Acércate a mí para pedirme un objeto."));
            return;
        }

        ResourceLocation itemId = ResourceLocation.tryParse(event.getRawText().trim());
        Item requestedItem = itemId == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
        if (requestedItem == Items.AIR) {
            player.sendSystemMessage(Component.literal("Foki: No encontré ese objeto. Escribe un ID válido, como minecraft:torch."));
            return;
        }

        ItemStack gift = new ItemStack(requestedItem);
        if (!player.getInventory().add(gift)) player.drop(gift, false);
        player.sendSystemMessage(Component.literal("Foki: Aquí tienes " + requestedItem.getName(gift).getString() + "."));
    }
}
