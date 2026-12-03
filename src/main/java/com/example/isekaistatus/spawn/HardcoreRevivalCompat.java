package com.example.isekaistatus.spawn;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * Hardcore Revival: ผู้เล่นที่มีคริสตัลจุดเกิด → ไม่เข้าสถานะ "ล้ม" ตายทันทีแล้วไปเกิดที่คริสตัล
 * ใช้ PlayerAboutToKnockOutEvent ของ HR (ยกเลิกได้) ผ่าน reflection จึงไม่ต้องพึ่ง HR ตอน compile
 */
public final class HardcoreRevivalCompat {
    public static void register() {
        try {
            Class<?> balm = Class.forName("net.blay09.mods.balm.api.Balm");
            Object events = balm.getMethod("getEvents").invoke(null);
            Class<?> evCls = Class.forName("net.blay09.mods.hardcorerevival.api.PlayerAboutToKnockOutEvent");
            Method getPlayer = evCls.getMethod("getPlayer");
            Method onEvent = Class.forName("net.blay09.mods.balm.api.event.BalmEvents").getMethod("onEvent", Class.class, Consumer.class);
            Consumer<Object> handler = ev -> {
                try {
                    if (getPlayer.invoke(ev) instanceof ServerPlayer p && RespawnHandler.hasCrystalRespawn(p))
                        ((net.minecraftforge.eventbus.api.Event) ev).setCanceled(true);
                } catch (Throwable t) {
                    IsekaiStatusMod.LOGGER.warn("[IsekaiStatus] Hardcore Revival hook failed", t);
                }
            };
            onEvent.invoke(events, evCls, handler);
            IsekaiStatusMod.LOGGER.info("[IsekaiStatus] Hardcore Revival found - players with a spawn crystal skip the downed state");
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.warn("[IsekaiStatus] Could not hook Hardcore Revival", t);
        }
    }

    private HardcoreRevivalCompat() {}
}
