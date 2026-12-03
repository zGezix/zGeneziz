package com.example.isekaistatus.grok;

import com.example.isekaistatus.IsekaiStatusMod;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** เฟส 0: /grok <ข้อความ> — ทดสอบ prompt และระบบคำสั่งโดยไม่ต้องใช้เสียง */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class GrokCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("grok")
                .requires(src -> src.getEntity() instanceof ServerPlayer p && VoiceCommandService.canUse(p))
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    VoiceCommandService.handleText(player, StringArgumentType.getString(ctx, "text"));
                    return 1;
                })));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VoiceCommandService.forget(event.getEntity().getUUID());
    }

    private GrokCommand() {}
}
