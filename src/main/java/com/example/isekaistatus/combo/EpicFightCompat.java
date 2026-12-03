package com.example.isekaistatus.combo;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * ทำให้เป้าหมายล้มนอน (Knockdown) ด้วยระบบของ Epic Fight ผ่าน reflection
 * จึงไม่ต้องคอมไพล์กับ Epic Fight และ mod ยังทำงานได้บนเซิร์ฟที่ไม่มี Epic Fight
 * อ้างอิง Epic Fight 20.14.17 (1.20.1):
 *   EpicFightCapabilities.getEntityPatch(Entity, Class) → LivingEntityPatch
 *   LivingEntityPatch.applyStun(StunType.KNOCKDOWN, float)
 *   สำรอง: LivingEntityPatch.playAnimationSynchronized(Animations.BIPED_KNOCKDOWN, 0f)
 */
public final class EpicFightCompat {
    private static boolean tried = false, ok = false;
    private static Method getPatch, applyStun, playSync;
    private static Class<?> patchClass;
    private static Object knockdownType, knockdownAnim;

    private static void init() {
        if (tried) return;
        tried = true;
        if (!ModList.get().isLoaded("epicfight")) return;
        try {
            Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
            patchClass = Class.forName("yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch");
            getPatch = caps.getMethod("getEntityPatch", Entity.class, Class.class);
            Class<?> stun = Class.forName("yesman.epicfight.world.damagesource.StunType");
            for (Object c : stun.getEnumConstants()) if (((Enum<?>) c).name().equals("KNOCKDOWN")) knockdownType = c;
            applyStun = patchClass.getMethod("applyStun", stun, float.class);
            try {
                Class<?> anims = Class.forName("yesman.epicfight.gameasset.Animations");
                Field f = anims.getField("BIPED_KNOCKDOWN");
                knockdownAnim = f.get(null);
                for (Method m : patchClass.getMethods()) {
                    if (m.getName().equals("playAnimationSynchronized") && m.getParameterCount() == 2) { playSync = m; break; }
                }
            } catch (Throwable ignored) {
            }
            ok = knockdownType != null;
            IsekaiStatusMod.LOGGER.info("[IsekaiStatus] Epic Fight knockdown support: {}", ok);
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.warn("[IsekaiStatus] Epic Fight API not compatible, using vanilla knockback only: {}", t.toString());
        }
    }

    /** @return true ถ้าสั่งล้มด้วย Epic Fight สำเร็จ */
    public static boolean knockdown(LivingEntity target) {
        init();
        if (!ok) return false;
        try {
            Object patch = getPatch.invoke(null, target, patchClass);
            if (patch == null) return false;
            Object r = applyStun.invoke(patch, knockdownType, 2.0f);
            if (Boolean.TRUE.equals(r)) return true;
            if (playSync != null && knockdownAnim != null) {
                playSync.invoke(patch, knockdownAnim, 0f);
                return true;
            }
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.debug("[IsekaiStatus] Epic Fight knockdown failed: {}", t.toString());
        }
        return false;
    }

    /** ผู้เล่นใส่ passive Counter Burst ของ Epic Fight อยู่ไหม (ไม่มี Epic Fight = ถือว่าใส่) */
    public static boolean hasPassive(net.minecraft.server.level.ServerPlayer p) {
        if (!ModList.get().isLoaded("epicfight")) return true;
        if (!com.example.isekaistatus.config.IsekaiConfig.BURST_REQUIRE_PASSIVE.get()) return true;
        try {
            return com.example.isekaistatus.combo.ef.EpicFightIntegration.isEquipping(p);
        } catch (Throwable t) {
            return true;
        }
    }

    private EpicFightCompat() {}
}
