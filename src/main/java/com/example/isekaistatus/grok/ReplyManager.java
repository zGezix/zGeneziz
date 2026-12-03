package com.example.isekaistatus.grok;

import com.example.isekaistatus.config.GrokConfig;
import com.example.isekaistatus.network.GrokSpeakS2CPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** แสดงข้อความตอบกลับ "Grok: ..." ในแชทหรือ action bar ตาม config */
public final class ReplyManager {

    public static void sendKey(ServerPlayer player, String key) {
        send(player, GrokConfig.reply(key));
    }

    public static void send(ServerPlayer player, String text) {
        String line;
        try {
            line = String.format(GrokConfig.REPLY_FORMAT.get(), GrokConfig.ASSISTANT_NAME.get(), text);
        } catch (Exception e) {
            line = GrokConfig.ASSISTANT_NAME.get() + ": " + text;
        }
        Component msg = Component.literal(line);
        GrokConfig.DisplayMode mode = GrokConfig.DISPLAY_MODE.get();
        if (mode != GrokConfig.DisplayMode.ACTION_BAR) player.sendSystemMessage(msg);
        if (mode != GrokConfig.DisplayMode.CHAT) player.displayClientMessage(msg, true);
        if (GrokConfig.SEND_TTS.get()) ModMessages.sendToPlayer(new GrokSpeakS2CPacket(text), player);
    }

    /** ข้อความสถานะสั้นๆ บน action bar (ไม่อ่านออกเสียง) */
    public static void status(ServerPlayer player, String key) {
        player.displayClientMessage(Component.literal("§b" + GrokConfig.reply(key)), true);
    }

    private ReplyManager() {}
}
