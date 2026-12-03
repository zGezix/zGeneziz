package com.example.isekaistatus.client.datapad;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;

import static com.example.isekaistatus.client.datapad.Ui.*;

/**
 * ช่องมองภาพของกล้อง Datapad: เมาส์ยังหันมุมกล้องได้ (ล็อกเคอร์เซอร์ไว้)
 * คลิกซ้าย = ถ่าย • คลิกขวา / Esc = ยกเลิก • ล้อเมาส์ = ซูม
 */
public class CameraScreen extends Screen {
    private float zoom = 1f;
    private boolean shooting, leaving;
    private boolean prevHideGui;
    private final long openedAt = System.currentTimeMillis();

    public CameraScreen() {
        super(Component.literal("Camera"));
    }

    public float zoom() { return zoom; }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        prevHideGui = mc.options.hideGui;
        mc.options.hideGui = true;
        setGrab(true);
    }

    /** ล็อกเมาส์ไว้ทั้งที่หน้าจอนี้เปิดอยู่ เพื่อให้หันมุมกล้องได้ */
    private static void setGrab(boolean grab) {
        Minecraft mc = Minecraft.getInstance();
        MouseHandler mh = mc.mouseHandler;
        try {
            ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mh, grab, "f_91520_");
            double x = mc.getWindow().getScreenWidth() / 2.0, y = mc.getWindow().getScreenHeight() / 2.0;
            InputConstants.grabOrReleaseMouse(mc.getWindow().getWindow(), grab ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL, x, y);
            if (grab) mh.setIgnoreFirstMove();
        } catch (Throwable ignored) {}
    }

    @Override
    public void removed() {
        Minecraft.getInstance().options.hideGui = prevHideGui;
        setGrab(false);
        super.removed();
    }

    @Override
    public void onClose() {
        if (leaving) return;
        leaving = true;
        Minecraft.getInstance().setScreen(new DatapadScreen(DatapadScreen.App.COMPOSE));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (shooting) return true;
        if (button == 0) {
            shooting = true;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_LOOM_TAKE_RESULT, 1.8f, 0.8f));
            DatapadClient.shoot();
        } else if (button == 1) onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        zoom = Math.max(1f, Math.min(4f, zoom + (float) delta * 0.25f));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE) return mouseClicked(0, 0, 0);
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (shooting) return; // เฟรมที่ถ่ายต้องไม่มี UI
        int w = width, h = height;
        float in = Math.min(1f, (System.currentTimeMillis() - openedAt) / 250f);
        int m = 18 + (int) ((1 - in) * 20);
        int c = alpha(0xFFFFFFFF, 0.9f * in), L = 22;
        // มุมกรอบ
        g.fill(m, m, m + L, m + 2, c); g.fill(m, m, m + 2, m + L, c);
        g.fill(w - m - L, m, w - m, m + 2, c); g.fill(w - m - 2, m, w - m, m + L, c);
        g.fill(m, h - m - 2, m + L, h - m, c); g.fill(m, h - m - L, m + 2, h - m, c);
        g.fill(w - m - L, h - m - 2, w - m, h - m, c); g.fill(w - m - 2, h - m - L, w - m, h - m, c);
        // เส้นแบ่ง 3 ส่วน
        int gl = alpha(0xFFFFFFFF, 0.18f * in);
        g.fill(w / 3, m, w / 3 + 1, h - m, gl); g.fill(w * 2 / 3, m, w * 2 / 3 + 1, h - m, gl);
        g.fill(m, h / 3, w - m, h / 3 + 1, gl); g.fill(m, h * 2 / 3, w - m, h * 2 / 3 + 1, gl);
        // จุดโฟกัส
        float pulse = 1f + 0.08f * (float) Math.sin(System.currentTimeMillis() / 180.0);
        int fs = (int) (16 * pulse), cx = w / 2, cy = h / 2, fc = alpha(0xFFFFE066, 0.95f * in);
        g.fill(cx - fs, cy - fs, cx - fs + 6, cy - fs + 1, fc); g.fill(cx - fs, cy - fs, cx - fs + 1, cy - fs + 6, fc);
        g.fill(cx + fs - 6, cy - fs, cx + fs, cy - fs + 1, fc); g.fill(cx + fs - 1, cy - fs, cx + fs, cy - fs + 6, fc);
        g.fill(cx - fs, cy + fs - 1, cx - fs + 6, cy + fs, fc); g.fill(cx - fs, cy + fs - 6, cx - fs + 1, cy + fs, fc);
        g.fill(cx + fs - 6, cy + fs - 1, cx + fs, cy + fs, fc); g.fill(cx + fs - 1, cy + fs - 6, cx + fs, cy + fs, fc);
        g.fill(cx, cy - 2, cx + 1, cy + 3, fc); g.fill(cx - 2, cy, cx + 3, cy + 1, fc);
        // แถบบน
        LocalTime t = LocalTime.now();
        circle(g, m + 12, m + 14, 3, System.currentTimeMillis() / 500 % 2 == 0 ? 0xFFFF5470 : 0x55FF5470);
        g.drawString(font, "CAMERA", m + 20, m + 10, TEXT, true);
        String time = String.format("%02d:%02d", t.getHour(), t.getMinute());
        g.drawString(font, time, w - m - 10 - font.width(time), m + 10, TEXT, true);
        String zs = String.format("%.1fx", zoom);
        rrect(g, w / 2 - 16, m + 6, 32, 14, 7, 0x88000000);
        g.drawCenteredString(font, zs, w / 2, m + 9, zoom > 1.01f ? 0xFFFFE066 : TEXT);
        // ปุ่มชัตเตอร์ + คำแนะนำ
        int by = h - m - 34;
        ring(g, w / 2f, by, 14, 2.5f, 0xEEFFFFFF);
        circle(g, w / 2f, by, 10, 0xDDFFFFFF);
        String hint = "คลิกซ้าย / Space = ถ่าย   •   คลิกขวา / Esc = ยกเลิก   •   ล้อเมาส์ = ซูม";
        rrect(g, w / 2 - font.width(hint) / 2 - 10, h - m - 14, font.width(hint) + 20, 14, 7, 0x88000000);
        g.drawCenteredString(font, hint, w / 2, h - m - 11, TEXT);
    }
}
