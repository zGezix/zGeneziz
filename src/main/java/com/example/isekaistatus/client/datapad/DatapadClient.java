package com.example.isekaistatus.client.datapad;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.client.KeyBindings;
import com.example.isekaistatus.config.ClientSettings;
import com.example.isekaistatus.datapad.CallManager;
import com.example.isekaistatus.datapad.DatapadOpC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** สถานะ Datapad ฝั่ง client: ข้อมูลล่าสุด, สายโทร, แจ้งเตือน, กล้อง */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = Dist.CLIENT)
public final class DatapadClient {
    public static CompoundTag state = new CompoundTag();
    public static long serverOffset;

    public static int callState;
    public static String callName = "", callNumber = "";
    public static long callStart;

    public record Toast(int type, String title, String body, long at) {}
    public static final List<Toast> TOASTS = new ArrayList<>();

    private static boolean capturePending, prevHideGui;
    private static int captureDelay;
    private static BufferedImage captured;
    private static int ringTick;

    public static long now() { return System.currentTimeMillis() + serverOffset; }

    public static void op(String op, CompoundTag data) {
        ModMessages.sendToServer(new DatapadOpC2SPacket(op, data));
    }

    public static void op(String op) { op(op, new CompoundTag()); }

    public static void open() {
        Minecraft.getInstance().setScreen(new DatapadScreen(null));
    }

    public static void onState(CompoundTag tag) {
        state = tag;
        serverOffset = tag.getLong("now") - System.currentTimeMillis();
        if (Minecraft.getInstance().screen instanceof DatapadScreen s) s.onState();
    }

    public static void onEvent(int type, String title, String body) {
        Minecraft mc = Minecraft.getInstance();
        boolean open = mc.screen instanceof DatapadScreen;
        if (type == 0) { if (open) op("sync"); return; }
        if (type == 3) {
            if (mc.screen instanceof DatapadScreen s) s.flash(body);
            else TOASTS.add(new Toast(type, title, body, System.currentTimeMillis()));
            return;
        }
        TOASTS.add(new Toast(type, title, body, System.currentTimeMillis()));
        while (TOASTS.size() > 4) TOASTS.remove(0);
        if (ClientSettings.DATAPAD_NOTIFY_SOUND.get()) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, type == 2 ? 1.5f : 1.8f));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, type == 2 ? 1.2f : 1.4f));
        }
        if (open) op("sync");
    }

    public static void onCall(int st, String name, String number, long elapsed) {
        callState = st;
        callName = name;
        callNumber = number;
        callStart = System.currentTimeMillis() - elapsed;
        ringTick = 0;
        if (Minecraft.getInstance().screen instanceof DatapadScreen s) s.onCallChanged();
    }

    // ---------- กล้อง ----------
    public static void startCapture() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        prevHideGui = mc.options.hideGui;
        mc.options.hideGui = true;
        capturePending = true;
        captureDelay = 4;
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !capturePending) return;
        if (captureDelay-- > 0) return;
        capturePending = false;
        Minecraft mc = Minecraft.getInstance();
        try (NativeImage shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            captured = ImageUtil.fromNative(shot);
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.error("[Datapad] capture failed", t);
            captured = null;
        }
        mc.options.hideGui = prevHideGui;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { callState = 0; return; }

        if (captured != null) {
            BufferedImage img = captured;
            captured = null;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_LOOM_TAKE_RESULT, 1.6f));
            DatapadScreen s = new DatapadScreen(null);
            s.openCompose(img);
            mc.setScreen(s);
        }

        while (KeyBindings.CALL_ACCEPT_KEY.consumeClick()) if (callState == CallManager.INCOMING) op("call_accept");
        while (KeyBindings.CALL_END_KEY.consumeClick()) if (callState != CallManager.IDLE) op("call_end");

        ringTick++;
        if (callState == CallManager.INCOMING && ClientSettings.DATAPAD_RINGTONE.get()) {
            int p = ringTick % 40;
            if (p == 0 || p == 4 || p == 8) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, p == 4 ? 1.6f : 1.2f));
        } else if (callState == CallManager.OUTGOING && ringTick % 50 == 0) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 0.8f));
        }
        long t = System.currentTimeMillis();
        TOASTS.removeIf(x -> t - x.at() > 5000);
    }

    private DatapadClient() {}
}
