package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.Executor;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * ตัวเล่นวิดีโอผ่าน WaterMedia 3 (เรียกด้วย reflection: ไม่ต้องรวมไฟล์ WaterMedia ไว้ในม็อด และม็อดยังทำงานได้ถ้าไม่มี)
 */
public final class WaterVideo {
    private final Object player;
    private static Method mGetMrl, mCreate, mStatus;
    private static Class<?> cPlayer;

    private WaterVideo(Object player) { this.player = player; }

    public static boolean available() { return ModList.get().isLoaded("watermedia"); }

    /** เริ่มโหลดแบบหยุดไว้ (startPaused) — คืน null ถ้าใช้ไม่ได้ */
    public static WaterVideo open(String uri) {
        if (!available()) return null;
        try {
            if (mGetMrl == null) {
                Class<?> api = Class.forName("org.watermedia.api.media.MediaAPI");
                Class<?> mrl = Class.forName("org.watermedia.api.media.MRL");
                mGetMrl = api.getMethod("getMRL", String.class);
                mCreate = api.getMethod("createPlayer", mrl, Supplier.class, Supplier.class);
                cPlayer = Class.forName("org.watermedia.api.media.players.MediaPlayer");
                mStatus = cPlayer.getMethod("status");
            }
            Object mrl = mGetMrl.invoke(null, uri);
            Supplier<Object> gfx = WaterVideo::buildGl;
            Supplier<Object> sfx = () -> {
                try { return Class.forName("org.watermedia.api.media.engines.ALEngine").getMethod("buildDefault").invoke(null); }
                catch (Throwable t) { throw new RuntimeException(t); }
            };
            Object p = mCreate.invoke(null, mrl, gfx, sfx);
            if (p == null) return null;
            cPlayer.getMethod("startPaused").invoke(p);
            return new WaterVideo(p);
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.warn("[Cutscene] WaterMedia open failed: {}", t.toString());
            return null;
        }
    }

    /** GL engine ที่ใช้ GlStateManager ของ Minecraft (cache สถานะ GL จะได้ไม่เพี้ยน) */
    private static Object buildGl() {
        try {
            Class<?> b = Class.forName("org.watermedia.api.media.engines.GLEngine$Builder");
            Class<?> bind = Class.forName("org.watermedia.api.media.engines.GLEngine$BindConsumer");
            Class<?> tex = Class.forName("org.watermedia.api.media.engines.GLEngine$TexParamConsumer");
            Object bu = b.getConstructor(Thread.class, Executor.class).newInstance(Thread.currentThread(), (Executor) Minecraft.getInstance());
            b.getMethod("setGenTexture", IntSupplier.class).invoke(bu, (IntSupplier) GlStateManager::_genTexture);
            b.getMethod("setDelTexture", IntConsumer.class).invoke(bu, (IntConsumer) GlStateManager::_deleteTexture);
            b.getMethod("setActiveTexture", IntConsumer.class).invoke(bu, (IntConsumer) GlStateManager::_activeTexture);
            b.getMethod("setBindVertexArray", IntConsumer.class).invoke(bu, (IntConsumer) GlStateManager::_glBindVertexArray);
            b.getMethod("setBindTexture", bind).invoke(bu, proxy(bind, a -> {
                if (a[0] == 3553) GlStateManager._bindTexture(a[1]); else org.lwjgl.opengl.GL11.glBindTexture(a[0], a[1]);
            }));
            b.getMethod("setTexParameter", tex).invoke(bu, proxy(tex, a -> GlStateManager._texParameter(a[0], a[1], a[2])));
            b.getMethod("setPixelStore", bind).invoke(bu, proxy(bind, a -> GlStateManager._pixelStore(a[0], a[1])));
            b.getMethod("setBindFrameBuffer", bind).invoke(bu, proxy(bind, a -> GlStateManager._glBindFramebuffer(a[0], a[1])));
            b.getMethod("setBindBuffer", bind).invoke(bu, proxy(bind, a -> GlStateManager._glBindBuffer(a[0], a[1])));
            return b.getMethod("build").invoke(bu);
        } catch (Throwable t) { throw new RuntimeException(t); }
    }

    private interface Ints { void run(int[] a); }

    private static Object proxy(Class<?> iface, Ints fn) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, (o, m, args) -> {
            if (m.getName().equals("accept") && args != null) {
                int[] a = new int[args.length];
                for (int i = 0; i < args.length; i++) a[i] = (Integer) args[i];
                fn.run(a);
                return null;
            }
            return switch (m.getName()) {
                case "hashCode" -> System.identityHashCode(o);
                case "equals" -> o == args[0];
                case "toString" -> "IsekaiGLProxy";
                default -> null;
            };
        });
    }

    private Object call(String name, Object... args) {
        try {
            for (Method m : cPlayer.getMethods())
                if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(player, args);
        } catch (Throwable t) { IsekaiStatusMod.LOGGER.debug("[Cutscene] {} failed: {}", name, t.toString()); }
        return null;
    }

    private boolean bool(String name) { return Boolean.TRUE.equals(call(name)); }

    public String status() { try { return String.valueOf(mStatus.invoke(player)); } catch (Throwable t) { return "ERROR"; } }
    public boolean ready() { String s = status(); return s.equals("PAUSED") || s.equals("PLAYING"); }
    public boolean error() { return bool("error"); }
    public boolean ended() { return bool("ended") || status().equals("STOPPED"); }
    public boolean buffering() { return bool("buffering") || bool("loading"); }
    public void play() { call("resume"); }
    public void stop() { call("stop"); }
    public void volume(int v) { call("volume", v); }
    public int texture() { Object t = call("texture"); return t instanceof Long l ? (int) (long) l : 0; }
    public int width() { Object v = call("width"); return v instanceof Integer i ? i : 0; }
    public int height() { Object v = call("height"); return v instanceof Integer i ? i : 0; }
    public long time() { Object v = call("time"); return v instanceof Long l ? l : 0; }
    public long duration() { Object v = call("duration"); return v instanceof Long l ? l : 0; }
    public void release() { call("release"); }
}
