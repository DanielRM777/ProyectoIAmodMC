package com.dreadborn;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import com.dreadborn.entity.DreadbornEntity;
import com.dreadborn.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Dreadborn.MODID, dist = Dist.CLIENT)
public class DreadbornClient {
    public DreadbornClient(IEventBus modEventBus, ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(Renderers::registerRenderers);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        Dreadborn.LOGGER.info("HELLO FROM CLIENT SETUP");
        Dreadborn.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }

    public static final class Renderers {
        private static final ResourceLocation FOKI_TEXTURE = ResourceLocation.fromNamespaceAndPath(Dreadborn.MODID, "textures/entity/foki.png");
        private static final ResourceLocation HOSTILE_TEXTURE = ResourceLocation.fromNamespaceAndPath(Dreadborn.MODID, "textures/entity/dreadborn_hostile.png");

        private Renderers() {
        }

        public static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.DREADBORN.get(), context -> {
                HumanoidMobRenderer<DreadbornEntity, HumanoidModel<DreadbornEntity>> renderer =
                        new HumanoidMobRenderer<>(context,
                                new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F) {
                            @Override
                            public ResourceLocation getTextureLocation(DreadbornEntity entity) {
                                return entity.getCustomName() != null && entity.getCustomName().getString().equals("Dreadborn")
                                        ? HOSTILE_TEXTURE : FOKI_TEXTURE;
                            }
                        };
                renderer.addLayer(new HumanoidArmorLayer<>(renderer,
                        new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                        new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)),
                        context.getModelManager()));
                renderer.addLayer(new ItemInHandLayer<>(renderer, context.getItemInHandRenderer()));
                return renderer;
            });
        }
    }
}
