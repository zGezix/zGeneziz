package com.example.isekaistatus.client.datapad;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import static com.example.isekaistatus.client.datapad.Ui.*;

/**
 * ช่องมองของแอป Scanner: หันกล้องได้ เล็งผู้เล่นกลางจอ (ไกลสุด 48 บล็อก) แล้วคลิกเพื่อสแกนทีละคน
 */
public class ScannerScreen extends Screen {
    private static final int TEAL = 0xFF3DE0C8;
    private boolean prevHideGui, leaving;
    private final long openedAt = System.currentTimeMillis();
    private Player target;
    private long lockSince;

    public ScannerScreen() { super(Component.literal("Scanner")); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        prevHideGui = mc.options.hideGui;
        mc.options.hideGui = true;
        CameraScreen.setGrab(true);
    }

    @Override
    public void removed() {
        Minecraft.getInstance().options.hideGui = prevHideGui;
        CameraScreen.setGrab(false);
        super.removed();
    }

    @Override
    public void onClose() {
        if (leaving) return;
        leaving = true;
        Minecraft.getInstance().setScreen(new DatapadScreen(DatapadScreen.App.SCANNER));
    }

    @Override
    public void tick() {
        Player t = pick();
        if (t != target) { target = t; lockSince = System.currentTimeMillis(); }
    }

    /** ผู้เล่นที่อยู่กลางจอ (มองทะลุบล็อกไม่ได้) */
    private static Player pick() {
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (cam == null || mc.level == null) return null;
        double range = 48;
        Vec3 eye = cam.getEyePosition(1f), look = cam.getViewVector(1f), end = eye.add(look.scale(range));
        HitResult block = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, cam));
        double max = block.getType() == HitResult.Type.MISS ? range : block.getLocation().distanceTo(eye);
        AABB box = cam.getBoundingBox().expandTowards(look.scale(max)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(cam, eye, eye.add(look.scale(max)), box,
                e -> e instanceof Player p && p != mc.player && !p.isSpectator() && !p.isInvisible(), max * max);
        return hit != null && hit.getEntity() instanceof Player p ? p : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 1) { onClose(); return true; }
        if (button != 0) return true;
        Minecraft mc = Minecraft.getInstance();
        if (target == null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.6f));
            return true;
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_POWER_SELECT, 1.6f, 0.7f));
        CompoundTag a = new CompoundTag();
        a.putUUID("id", target.getUUID());
        DatapadClient.op("scan", a);
        leaving = true;
        DatapadScreen s = new DatapadScreen(DatapadScreen.App.SCAN_CARD);
        s.startScanWait();
        mc.setScreen(s);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE) return mouseClicked(0, 0, 0);
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int w = width, h = height, cx = w / 2, cy = h / 2;
        float in = Math.min(1f, (System.currentTimeMillis() - openedAt) / 250f);
        // ขอบจอโทนเขียวฟ้า + เส้นสแกน
        g.fillGradient(0, 0, w, 40, alpha(0xFF041A1C, 0.6f * in), 0);
        g.fillGradient(0, h - 40, w, h, 0, alpha(0xFF041A1C, 0.6f * in));
        int sl = (int) ((System.currentTimeMillis() / 8) % h);
        g.fill(0, sl, w, sl + 1, alpha(TEAL, 0.15f * in));
        boolean lock = target != null;
        float lk = lock ? Math.min(1f, (System.currentTimeMillis() - lockSince) / 250f) : 0;
        int col = alpha(lock ? TEAL : 0xFFFFFFFF, 0.9f * in);
        float rr = 26 - lk * 8;
        ring(g, cx, cy, rr, 1.5f, col);
        int L = 7;
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            g.fill(cx + sgn * (int) (rr + 3), cy, cx + sgn * (int) (rr + 3 + L), cy + 1, col);
            g.fill(cx, cy + sgn * (int) (rr + 3), cx + 1, cy + sgn * (int) (rr + 3 + L), col);
        }
        circle(g, cx + 0.5f, cy + 0.5f, 1.5f, col);
        // ป้ายเป้าหมาย
        String top = lock ? "TARGET LOCKED" : "SCANNING…";
        g.drawCenteredString(font, top, cx, cy - (int) rr - 22, col);
        if (lock) {
            String n = target.getGameProfile().getName();
            int bw = font.width(n) + 16;
            rrect(g, cx - bw / 2, cy + (int) rr + 10, bw, 14, 7, 0xAA041A1C);
            g.drawCenteredString(font, n, cx, cy + (int) rr + 13, TEAL);
            String d = String.format("%.1f m", Minecraft.getInstance().player.distanceTo(target));
            g.drawCenteredString(font, d, cx, cy + (int) rr + 28, 0xFFB8ECFF);
        }
        g.drawString(font, "◉ CELESTIX SCANNER", 14, 12, TEAL, true);
        String hint = lock ? "คลิกซ้าย / Space = สแกน   •   คลิกขวา / Esc = ยกเลิก" : "เล็งผู้เล่นให้อยู่กลางวง (ไกลสุด 48 บล็อก)";
        rrect(g, w / 2 - font.width(hint) / 2 - 10, h - 30, font.width(hint) + 20, 14, 7, 0x88000000);
        g.drawCenteredString(font, hint, w / 2, h - 27, 0xFFEAF4FF);
    }
}
