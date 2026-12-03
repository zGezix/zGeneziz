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
            while (KeyBindings.OPEN_STATUS_KEY.consumeClick()) {
                StatusOverlay.toggle();
            }
            while (KeyBindings.BURST_KEY.consumeClick()) {
                if (BurstHud.charges() > 0) {
                    com.example.isekaistatus.network.ModMessages.sendToServer(new com.example.isekaistatus.network.BurstC2SPacket());
                }
            }
        }

        /** คำสั่งฝั่ง client: /grokvoice list | /grokvoice test <ข้อความ> */
        @SubscribeEvent
        public static void onClientCommands(RegisterClientCommandsEvent event) {
            event.getDispatcher().register(Commands.literal("grokvoice")
                    .then(Commands.literal("list").executes(ctx -> {
                        msg("§7กำลังดึงรายชื่อเสียงจาก Windows...");
                        WindowsTts.listVoices(line -> Minecraft.getInstance().execute(() -> msg(line)));
                        return 1;
                    }))
                    .then(Commands.literal("test").then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                        WindowsTts.speak(StringArgumentType.getString(ctx, "text"));
                        return 1;
                    }))));
        }

        private static void msg(String s) {
            var p = Minecraft.getInstance().player;
            if (p != null) p.displayClientMessage(Component.literal(s), false);
        }
    }

    @Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ClientModBusEvents {
        @SubscribeEvent
        public static void onKeyRegister(RegisterKeyMappingsEvent event) {
            event.register(KeyBindings.OPEN_STATUS_KEY);
            event.register(KeyBindings.BURST_KEY);
            event.register(KeyBindings.CALL_ACCEPT_KEY);
            event.register(KeyBindings.CALL_END_KEY);
        }

        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("status_window", StatusOverlay.INSTANCE);
            event.registerAboveAll("counter_burst", BurstHud.INSTANCE);
            event.registerAboveAll("datapad", com.example.isekaistatus.client.datapad.DatapadHud.INSTANCE);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlocks.SPAWN_CRYSTAL_BE.get(), CrystalRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.ARENA_CORE.get(), ArenaCoreRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.THROWN_ARENA_CORE.get(),
                    ThrownArenaCoreRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.CRYSTAL_BURST.get(), CrystalBurstRenderer::new);
            event.registerEntityRenderer(com.example.isekaistatus.core.ModEntities.BURST_SHATTER.get(), BurstShatterRenderer::new);
        }
    }
}
