package com.dreadborn.registry;

import com.dreadborn.Dreadborn;
import com.dreadborn.entity.DreadbornEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Dreadborn.MODID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<EntityType<?>, EntityType<DreadbornEntity>> DREADBORN =
            ENTITY_TYPES.register("dreadborn", () -> EntityType.Builder.of(DreadbornEntity::new, MobCategory.CREATURE)
                    .sized(0.8F, 2.4F)
                    .clientTrackingRange(8)
                    .build("dreadborn:dreadborn"));

    public static final DeferredItem<SpawnEggItem> DREADBORN_SPAWN_EGG = Dreadborn.ITEMS.register("dreadborn_spawn_egg",
            () -> new SpawnEggItem(DREADBORN.get(), 0xFFFFFF, 0x87CEFA, new net.minecraft.world.item.Item.Properties()));

    private ModEntities() {
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DREADBORN.get(), DreadbornEntity.createAttributes().build());
    }
}
