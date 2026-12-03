package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.UUID;

/** เชื่อมกับ Figura ผ่าน reflection (ไม่ต้องพึ่ง Figura ตอนคอมไพล์) */
public final class HoloFigura {
    private static boolean init, ok;
    private static Method getForPlayer, getLoaded, setAvatar, udLoad, udMain, udClear, lalLoad;
    private static Field avatarNbt, lastPath;
    private static Class<?> userData;

    private static boolean ready() {
        if (init) return ok;
        init = true;
        if (!ModList.get().isLoaded("figura")) return false;
        try {
            Class<?> am = Class.forName("org.figuramc.figura.avatar.AvatarManager");
            Class<?> av = Class.forName("org.figuramc.figura.avatar.Avatar");
            userData = Class.forName("org.figuramc.figura.avatar.UserData");
            getForPlayer = am.getMethod("getAvatarForPlayer", UUID.class);
            getLoaded = am.getMethod("getLoadedAvatar", UUID.class);
            setAvatar = am.getMethod("setAvatar", UUID.class, CompoundTag.class);
            avatarNbt = av.getField("nbt");
            udMain = userData.getMethod("getMainAvatar");
            udClear = userData.getMethod("clear");
            try {
                Class<?> lal = Class.forName("org.figuramc.figura.avatar.local.LocalAvatarLoader");
                lalLoad = lal.getMethod("loadAvatar", Path.class, userData);
                lastPath = lal.getDeclaredField("lastLoadedPath");
                lastPath.setAccessible(true);
            } catch (Throwable ignored) {}
            ok = true;
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.warn("[Hologram] Figura API not found: {}", t.toString());
        }
        return ok;
    }

    public static boolean available() { return ready(); }

    /** avatar ที่ผู้เล่นคนนี้ใช้อยู่ตอนนี้ (null = ไม่มี/ยังไม่โหลด) */
    public static CompoundTag capture(UUID player) {
        if (!ready()) return null;
        try {
            Object a = getForPlayer.invoke(null, player);
            if (a == null) return null;
            CompoundTag nbt = (CompoundTag) avatarNbt.get(a);
            return nbt == null ? null : nbt.copy();
        } catch (Throwable t) { return null; }
    }

    public static boolean isLoaded(UUID id) {
        if (!ready()) return true;
        try { return getLoaded.invoke(null, id) != null; } catch (Throwable t) { return true; }
    }

    public static void apply(UUID fake, CompoundTag nbt) {
        if (!ready()) return;
        try { setAvatar.invoke(null, fake, nbt.copy()); } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.warn("[Hologram] apply figura failed: {}", t.toString());
        }
    }

    // ----- โหลดจากโฟลเดอร์ avatar ที่ลากมาวาง -----
    private static Object pendingUser, prevPath;
    private static long pendingSince;

    public static boolean startFolderLoad(Path folder) {
        if (!ready() || lalLoad == null) return false;
        try {
            prevPath = lastPath.get(null);
            pendingUser = userData.getConstructor(UUID.class).newInstance(UUID.nameUUIDFromBytes(("holo_tmp" + System.nanoTime()).getBytes()));
            pendingSince = System.currentTimeMillis();
            lalLoad.invoke(null, folder, pendingUser);
            return true;
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.warn("[Hologram] load folder failed: {}", t.toString());
            pendingUser = null;
            return false;
        }
    }

    /** เรียกทุกเฟรมจากหน้าจอ: คืน nbt เมื่อโหลดเสร็จ, "" ถ้ายังรอ, null ถ้าล้มเหลว/ไม่มีงาน */
    public static Object pollFolderLoad() {
        if (pendingUser == null) return null;
        try {
            Object a = udMain.invoke(pendingUser);
            CompoundTag nbt = a == null ? null : (CompoundTag) avatarNbt.get(a);
            if (nbt != null) { finish(); return nbt.copy(); }
            if (System.currentTimeMillis() - pendingSince > 15_000) { finish(); return null; }
            return "";
        } catch (Throwable t) { finish(); return null; }
    }

    private static void finish() {
        try { udClear.invoke(pendingUser); } catch (Throwable ignored) {}
        try { lastPath.set(null, prevPath); } catch (Throwable ignored) {}
        pendingUser = null;
    }

    private HoloFigura() {}
}
