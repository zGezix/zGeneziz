package com.example.isekaistatus.client;

import com.example.isekaistatus.config.ClientSettings;
import com.example.isekaistatus.network.CrystalInfoS2CPacket;
import net.minecraft.client.Minecraft;

/** โค้ดฝั่ง client ที่ถูกเรียกจาก packet (แยกไว้ไม่ให้เซิร์ฟเวอร์โหลดคลาส client) */
public final class ClientPacketHandler {
    public static void openStatus(boolean fromVoice) {
        int secs = fromVoice ? ClientSettings.STATUS_AUTO_CLOSE_SECONDS.get() : 0;
        StatusOverlay.open(secs * 1000L);
    }

    public static void speak(String text) {
        if (ClientSettings.TTS_ENABLED.get()) WindowsTts.speak(text);
    }

    public static void crystalInfo(CrystalInfoS2CPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SpawnCrystalScreen s && s.getPos().equals(p.pos)) {
            s.update(p);
        } else {
            mc.setScreen(new SpawnCrystalScreen(p));
        }
    }

    public static void phoneData(com.example.isekaistatus.network.PhoneDataS2CPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PhoneScreen s) s.update(p);
        else if (p.open) mc.setScreen(new PhoneScreen(p));
    }

    public static void coreConfig(com.example.isekaistatus.network.CoreConfigS2CPacket p) {
        Minecraft.getInstance().setScreen(new ArenaCoreScreen(p));
    }

    private ClientPacketHandler() {}
}
