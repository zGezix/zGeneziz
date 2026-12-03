package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.spawn.ModBlocks;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class ClientEvents {
    @Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = Dist.CLIENT)
    public static class ClientForgeEvents {
        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            while (KeyBindings.BURST_KEY.consumeClick()) {
                if (BurstHud.charges() > 0) {
                    com.example.isekaistatus.network.ModMessages.sendToServer(new com.example.isekaistatus.network.BurstC2SPacket());
                }
            }
        }
    }

    @Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ClientModBusEvents {
        @SubscribeEvent
        public static void onKeyRegister(RegisterKeyMappingsEvent event) {
            event.register(KeyBindings.BURST_KEY);
            event.register(KeyBindings.CALL_END_KEY);
        }

        /** โหลดโมเดลคริสตัลจุดเกิด (OBJ) ที่ไม่ได้ผูกกับบล็อกโดยตรง */
        @SubscribeEvent
        public static void onRegisterModels(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
            for (com.example.isekaistatus.spawn.CrystalType t : com.example.isekaistatus.spawn.CrystalType.values())
                for (String part : CrystalRenderer.PARTS) {
                    net.minecraft.resources.ResourceLocation id = CrystalRenderer.model(t, part);
                    if (net.minecraft.client.Minecraft.getInstance().getResourceManager()
                            .getResource(new net.minecraft.resources.ResourceLocation(id.getNamespace(), "models/" + id.getPath() + ".json")).isPresent())
                        event.register(id);
                }
        }

        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("counter_burst", BurstHud.INSTANCE);
            event.registerAboveAll("death_fx", DeathScreenOverlay.INSTANCE);
            event.registerAboveAll("datapad", com.example.isekaistatus.client.datapad.DatapadHud.INSTANCE);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlocks.SPAWN_CRYSTAL_BE.get(), CrystalRenderer::new);
            event.registerBlockEntityRenderer(ModBlocks.HOLOGRAM_BE.get(), HologramRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.ARENA_CORE.get(), ArenaCoreRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.THROWN_ARENA_CORE.get(),
                    ThrownArenaCoreRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.CRYSTAL_BURST.get(), CrystalBurstRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.BURST_SHATTER.get(), BurstShatterRenderer::new);
        }
    }
}
