package com.example.isekaistatus.client;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.Random;

import static com.example.isekaistatus.client.datapad.Ui.*;

/**
 * หน้าตายประจำโลก (ระหว่างเป็น spectator ก่อนเกิดใหม่)
 *  0 CYBER   : โดนแฮ็ก — ERROR เด้งรัวๆ จอกริช RGB แยก กำลังรีบูต
 *  1 FANTASY : คริสตัลโผล่กลางจอ ร้าว แล้วแตกกระจาย
 *  2 DEMON   : ถูกพิพากษา — วงแหวนเทพแตกเป็นสีเลือด เลือดไหลจากขอบจอ
 *  3 MONSTER : ถูกกลืนกิน — รอยกรงเล็บฉีกจอ วงเวทแดง คริสตัลแดงลอย
 */
public final class DeathScreenOverlay implements IGuiOverlay {
    public static final DeathScreenOverlay INSTANCE = new DeathScreenOverlay();
    private static int type = -1;
    private static long startMs, endMs;
    private static String cause = "";
    private static long seed;
    private static int soundStep;

    public static void start(int t, int ticks, String c) {
        type = t;
        startMs = System.currentTimeMillis();
        endMs = startMs + ticks * 50L;
        cause = c == null ? "" : c;
        seed = startMs;
        soundStep = 0;
        play(t == 0 ? SoundEvents.BEACON_DEACTIVATE : t == 1 ? SoundEvents.AMETHYST_BLOCK_RESONATE : t == 2 ? SoundEvents.WITHER_SPAWN : SoundEvents.RAVAGER_ROAR, t == 2 ? 0.25f : 0.6f, t == 0 ? 0.6f : 0.8f);
    }

    private static void play(net.minecraft.sounds.SoundEvent e, float vol, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, vol));
    }

    public static boolean active() { return type >= 0 && System.currentTimeMillis() < endMs; }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        if (!active()) { type = -1; return; }
        Minecraft mc = Minecraft.getInstance();
        Font f = mc.font;
        long now = System.currentTimeMillis();
        float t = (now - startMs) / 1000f, total = (endMs - startMs) / 1000f;
        float fade = Math.min(1f, (endMs - now) / 400f);
        sounds(t);
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        switch (type) {
            case 0 -> cyber(g, f, w, h, t, total, fade);
            case 1 -> fantasy(g, f, w, h, t, fade);
            case 2 -> demon(g, f, w, h, t, fade);
            default -> monster(g, f, w, h, t, fade);
        }
        // นับถอยหลัง + สาเหตุ
        int left = Math.max(0, (int) Math.ceil((endMs - now) / 1000.0));
        if (t > 1.2f) {
            float a = Math.min(1f, (t - 1.2f) / 0.5f) * fade;
            int accent = type == 0 ? 0xFF4FC3F7 : type == 1 ? 0xFFE07AFF : type == 2 ? 0xFFFFC94D : 0xFFFF5A3C;
            textC(g, f, cause, w / 2f, h - 46, alpha(0xFFB0BCC8, a), 0.85f);
            String cd = (type == 0 ? "RESPAWN IN " : "ฟื้นคืนที่คริสตัลของโลกในอีก ") + left + (type == 0 ? "s" : " วินาที");
            textC(g, f, cd, w / 2f, h - 32, alpha(accent, a), 1f);
        }
        g.pose().popPose();
    }

    private void sounds(float t) {
        if (type == 1 && soundStep == 0 && t > 1.5f) { soundStep = 1; play(SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 0.7f); play(SoundEvents.GLASS_BREAK, 0.8f, 0.9f); }
        if (type == 0 && t > soundStep * 0.18f && soundStep < 12) { soundStep++; play(SoundEvents.NOTE_BLOCK_BIT.value(), 0.35f, 0.5f + (soundStep % 4) * 0.15f); }
        if (type == 2 && soundStep == 0 && t > 0.8f) { soundStep = 1; play(SoundEvents.ANVIL_LAND, 0.5f, 0.5f); }
        if (type == 3 && t > 0.1f + soundStep * 0.12f && soundStep < 3) { soundStep++; play(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.6f + soundStep * 0.1f); }
    }

    // ================= ตัวช่วย =================
    private static float easeOut(float x) { x = Math.max(0, Math.min(1, x)); return 1 - (1 - x) * (1 - x) * (1 - x); }

    private static void line(GuiGraphics g, float x1, float y1, float x2, float y2, float wd, int col) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.5f) return;
        g.pose().pushPose();
        g.pose().translate(x1, y1, 0);
        g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.fill(0, (int) Math.floor(-wd / 2), (int) Math.ceil(len), (int) Math.max(1, Math.ceil(wd / 2)), col);
        g.pose().popPose();
    }

    /** คริสตัลทรงเพชร (ด้านซ้ายสว่าง ด้านขวาเข้ม) */
    private static void diamond(GuiGraphics g, float cx, float cy, float w, float h, int light, int dark, int core) {
        float top = cy - h * 0.6f, mid = cy - h * 0.1f, bot = cy + h * 0.4f;
        for (int y = (int) top; y <= (int) bot; y++) {
            float k = y < mid ? (y - top) / (mid - top) : 1 - (y - mid) / (bot - mid);
            int hw = Math.round(w / 2 * Math.max(0, k));
            if (hw <= 0) continue;
            g.fill((int) cx - hw, y, (int) cx, y + 1, light);
            g.fill((int) cx, y, (int) cx + hw, y + 1, dark);
            int iw = (int) (hw * 0.35f);
            if (iw > 0) g.fill((int) cx - iw, y, (int) cx + iw / 2, y + 1, core);
        }
    }

    private static void vignette(GuiGraphics g, int w, int h, int col, float a) {
        int c = alpha(col, a), z = col & 0xFFFFFF;
        int e = Math.max(40, h / 4);
        g.fillGradient(0, 0, w, e, c, z);
        g.fillGradient(0, h - e, w, h, z, c);
        for (int i = 0; i < e; i += 2) {
            int ca = alpha(col, a * (1 - i / (float) e));
            g.fill(i, 0, i + 2, h, ca);
            g.fill(w - i - 2, 0, w - i, h, ca);
        }
    }

    // ================= CYBER =================
    private static final String[] ERRORS = {
            "FATAL_EXCEPTION 0xDEAD0067", "NEURAL LINK SEVERED", "SYSTEM BREACH DETECTED", "player.exe หยุดทำงาน",
            "MEMORY DUMP FAILED", "ACCESS VIOLATION @ 0x000F66", "SIGNAL LOST", "UNAUTHORIZED ROOT ACCESS",
            "CORE TEMP CRITICAL", "VITAL SIGNS: NULL", "SEGMENTATION FAULT", "REBOOT REQUIRED"};

    private void cyber(GuiGraphics g, Font f, int w, int h, float t, float total, float fade) {
        Random r = new Random(seed);
        g.fill(0, 0, w, h, alpha(0xFF02060C, 0.78f * fade));
        // แสงวาบตอนเริ่ม
        if (t < 0.25f) g.fill(0, 0, w, h, alpha(0xFFFFFFFF, (0.25f - t) * 3f * fade));
        // เส้นสแกน
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, alpha(0xFF000000, 0.35f * fade));
        // ฝนเลขฐานสิบหก ด้านข้าง
        long tick = (long) (t * 14);
        Random hr = new Random(seed ^ 77);
        for (int col = 0; col < 10; col++) {
            int x = col < 5 ? 6 + col * 22 : w - 110 + (col - 5) * 22;
            int speed = 20 + hr.nextInt(40);
            for (int i = 0; i < h / 10 + 2; i++) {
                int y = (int) ((i * 10 + t * speed) % (h + 20)) - 10;
                String s = Integer.toHexString(new Random(col * 1000L + i + tick / 3).nextInt(0xFFFF)).toUpperCase();
                g.drawString(f, s, x, y, alpha(i % 7 == 0 ? 0xFFFF4D6D : 0xFF2EC4D6, 0.35f * fade), false);
            }
        }
        // แถบกริช
        Random gr = new Random(seed + (long) (t * 16));
        int bars = t < 1.2f ? 9 : 4;
        for (int i = 0; i < bars; i++) {
            int y = gr.nextInt(Math.max(1, h)), hh = 2 + gr.nextInt(12), dx = gr.nextInt(40) - 20;
            int c = gr.nextInt(3) == 0 ? 0xFFFF2D55 : gr.nextBoolean() ? 0xFF00E5FF : 0xFFFFFFFF;
            g.fill(dx, y, w + dx, y + hh, alpha(c, (0.12f + gr.nextFloat() * 0.3f) * fade));
        }
        // หน้าต่าง error เด้ง
        int shown = Math.min(ERRORS.length, (int) (t / 0.18f) + 1);
        for (int i = 0; i < shown; i++) {
            Random pr = new Random(seed * 31 + i);
            int bw = 150, bh = 46;
            int bx = 20 + pr.nextInt(Math.max(1, w - bw - 40)), by = 20 + pr.nextInt(Math.max(1, h - bh - 90));
            float age = t - i * 0.18f;
            int shake = age < 0.15f ? (int) ((pr.nextFloat() - 0.5f) * 8) : 0;
            bx += shake;
            g.fill(bx + 3, by + 3, bx + bw + 3, by + bh + 3, alpha(0xFF000000, 0.5f * fade));
            g.fill(bx, by, bx + bw, by + bh, alpha(0xFF0B0F16, 0.95f * fade));
            g.fill(bx, by, bx + bw, by + 12, alpha(0xFFD0102A, fade));
            g.drawString(f, "⚠ ERROR", bx + 4, by + 2, alpha(0xFFFFFFFF, fade), false);
            g.drawString(f, "✕", bx + bw - 10, by + 2, alpha(0xFFFFFFFF, fade), false);
            g.drawString(f, ERRORS[i], bx + 6, by + 18, alpha(0xFFFF8FA3, fade), false);
            g.fill(bx + bw - 44, by + bh - 14, bx + bw - 6, by + bh - 4, alpha(0xFF1F2A38, fade));
            g.drawString(f, "OK", bx + bw - 31, by + bh - 13, alpha(0xFFB8ECFF, fade), false);
            g.fill(bx, by, bx + bw, by + 1, alpha(0xFFFF4D6D, fade));
        }
        // ERROR ตัวใหญ่ RGB แยก
        float s = 5f;
        String big = "ERROR";
        boolean glitch = gr.nextInt(4) == 0;
        float jx = glitch ? (gr.nextFloat() - 0.5f) * 10 : 0;
        float cy = h / 2f - 26;
        textC(g, f, big, w / 2f - 3 + jx, cy, alpha(0xFFFF2D55, 0.8f * fade), s);
        textC(g, f, big, w / 2f + 3 - jx, cy, alpha(0xFF00E5FF, 0.8f * fade), s);
        if (gr.nextInt(9) != 0) textC(g, f, big, w / 2f, cy, alpha(0xFFFFFFFF, fade), s);
        textC(g, f, "SYSTEM BREACH  //  NEURAL LINK SEVERED", w / 2f, cy - 14, alpha(0xFFFF8FA3, fade), 1f);
        textC(g, f, "player.exe หยุดทำงาน — ข้อมูลร่างกายถูกลบ", w / 2f, cy + 46, alpha(0xFFB8ECFF, fade), 1f);
        // รีบูต
        float prog = Math.min(1f, t / total);
        int pw = Math.min(260, w - 60), px = w / 2 - pw / 2, py = h - 64;
        g.fill(px, py, px + pw, py + 8, alpha(0xFF101820, fade));
        g.fill(px + 1, py + 1, px + 1 + (int) ((pw - 2) * prog), py + 7, alpha(0xFF00E5FF, fade));
        for (int x = px + 4; x < px + pw; x += 8) g.fill(x, py + 1, x + 1, py + 7, alpha(0xFF02060C, 0.6f * fade));
        g.drawString(f, "REBOOTING", px, py - 10, alpha(0xFF4FC3F7, fade), false);
        String pc = (int) (prog * 100) + "%";
        g.drawString(f, pc, px + pw - f.width(pc), py - 10, alpha(0xFF4FC3F7, fade), false);
    }

    // ================= FANTASY / ISEKAI =================
    private void fantasy(GuiGraphics g, Font f, int w, int h, float t, float fade) {
        float bg = Math.min(1f, t / 0.4f);
        g.fill(0, 0, w, h, alpha(0xFF12041F, 0.72f * bg * fade));
        vignette(g, w, h, 0xFF2A0A40, 0.9f * fade);
        float cx = w / 2f, cy = h / 2f - 20;
        float shatter = 1.5f;
        Random r = new Random(seed);
        // ฝุ่นดาวลอยขึ้น
        for (int i = 0; i < 40; i++) {
            float x = r.nextFloat() * w, sp = 10 + r.nextFloat() * 30;
            float y = h - ((t * sp + r.nextFloat() * h) % (h + 10));
            g.fill((int) x, (int) y, (int) x + 1, (int) y + 1, alpha(0xFFF3C6FF, (0.3f + 0.5f * r.nextFloat()) * fade));
        }
        if (t < shatter) {
            float rise = easeOut(t / 0.9f);
            float y = cy + (1 - rise) * 60;
            float sc = 0.6f + 0.4f * rise;
            float pulse = 1 + 0.05f * (float) Math.sin(t * 12);
            for (int i = 4; i > 0; i--) circle(g, cx, y - 6, (26 + i * 10) * sc * pulse, alpha(0xFFE07AFF, 0.05f * rise * fade));
            ring(g, cx, y - 6, 46 * sc * pulse, 1.5f, alpha(0xFFF3C6FF, 0.5f * rise * fade));
            float shake = t > 1.0f ? (float) Math.sin(t * 90) * 2 * (t - 1.0f) * 2 : 0;
            diamond(g, cx + shake, y, 46 * sc, 92 * sc, alpha(0xFFF0B8FF, fade), alpha(0xFF9B3FD6, fade), alpha(0xFFFFFFFF, 0.55f * fade));
            // รอยร้าว
            if (t > 1.0f) {
                float k = Math.min(1f, (t - 1.0f) / 0.45f);
                Random cr = new Random(seed ^ 99);
                for (int c = 0; c < 6; c++) {
                    float px = cx + shake, py = y - 8;
                    double ang = cr.nextDouble() * Math.PI * 2;
                    for (int s = 0; s < 4; s++) {
                        float len = (6 + cr.nextFloat() * 9) * sc * k;
                        ang += (cr.nextDouble() - 0.5) * 1.2;
                        float nx = px + (float) Math.cos(ang) * len, ny = py + (float) Math.sin(ang) * len * 1.6f;
                        line(g, px, py, nx, ny, 1.2f, alpha(0xFFFFFFFF, fade));
                        px = nx; py = ny;
                    }
                }
            }
        } else {
            float k = t - shatter;
            if (k < 0.3f) g.fill(0, 0, w, h, alpha(0xFFFFFFFF, (0.3f - k) / 0.3f * 0.8f * fade));
            // เศษคริสตัลกระเด็น
            Random sr = new Random(seed ^ 1234);
            float a = Math.max(0, 1 - k / 2.2f) * fade;
            for (int i = 0; i < 34; i++) {
                double ang = sr.nextDouble() * Math.PI * 2;
                float sp = 90 + sr.nextFloat() * 220;
                float dist = sp * easeOut(Math.min(1f, k / 1.4f));
                float px = cx + (float) Math.cos(ang) * dist, py = cy + (float) Math.sin(ang) * dist + k * k * 25;
                float size = 4 + sr.nextFloat() * 9;
                g.pose().pushPose();
                g.pose().translate(px, py, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(sr.nextFloat() * 360 + k * (200 + sr.nextFloat() * 400)));
                diamond(g, 0, 0, size, size * 1.8f, alpha(0xFFF0B8FF, a), alpha(0xFF9B3FD6, a), alpha(0xFFFFFFFF, 0.4f * a));
                g.pose().popPose();
            }
            for (int i = 0; i < 4; i++) ring(g, cx, cy, 20 + k * (160 + i * 60), 2f, alpha(0xFFF3C6FF, Math.max(0, 0.6f - k * 0.5f) * fade));
        }
        if (t > 1.7f) {
            float a = Math.min(1f, (t - 1.7f) / 0.6f) * fade;
            textC(g, f, "YOU HAVE FALLEN", w / 2f, h / 2f - 14, alpha(0xFFF3C6FF, a), 3f);
            textC(g, f, "ความทรงจำของคุณแตกสลายเป็นเสี่ยงๆ", w / 2f, h / 2f + 18, alpha(0xFFE0B8F5, a), 1.1f);
            star(g, w / 2f - 120, h / 2f - 2, 5, alpha(0xFFE07AFF, a));
            star(g, w / 2f + 120, h / 2f - 2, 5, alpha(0xFFE07AFF, a));
        }
    }

    // ================= GOD / DEMON =================
    private void demon(GuiGraphics g, Font f, int w, int h, float t, float fade) {
        float bg = Math.min(1f, t / 0.5f);
        g.fill(0, 0, w, h, alpha(0xFF140003, 0.75f * bg * fade));
        vignette(g, w, h, 0xFF8A0010, 0.85f * fade);
        // เลือดไหลจากขอบบน
        Random r = new Random(seed);
        for (int i = 0; i < 26; i++) {
            float x = r.nextFloat() * w, sp = 30 + r.nextFloat() * 120, wd = 2 + r.nextFloat() * 4;
            float len = Math.min(h * (0.2f + r.nextFloat() * 0.5f), t * sp);
            g.fill((int) x, 0, (int) (x + wd), (int) len, alpha(0xFF7A0010, 0.9f * fade));
            circle(g, x + wd / 2, len, wd * 0.9f, alpha(0xFF9A0016, 0.9f * fade));
        }
        float cx = w / 2f, cy = h / 2f - 10;
        // วงเวทหมุน
        float rot = t * 25;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(rot));
        ring(g, 0, 0, 92, 1.5f, alpha(0xFFB01020, 0.7f * fade));
        ring(g, 0, 0, 78, 1f, alpha(0xFFB01020, 0.5f * fade));
        for (int i = 0; i < 24; i++) {
            g.pose().pushPose();
            g.pose().mulPose(Axis.ZP.rotationDegrees(i * 15));
            g.fill(-2, -88, 2, -82, alpha(i % 2 == 0 ? 0xFFFFC94D : 0xFFD01828, 0.8f * fade));
            g.pose().popPose();
        }
        for (int i = 0; i < 5; i++) {
            double a1 = Math.toRadians(-90 + i * 144), a2 = Math.toRadians(-90 + (i + 1) * 144);
            line(g, (float) Math.cos(a1) * 78, (float) Math.sin(a1) * 78, (float) Math.cos(a2) * 78, (float) Math.sin(a2) * 78, 1.2f, alpha(0xFFD01828, 0.6f * fade));
        }
        g.pose().popPose();
        // วงแหวนเทพแตก
        float hy = cy - 70;
        float brk = Math.max(0, t - 0.8f);
        int col = lerp(0xFFFFD86B, 0xFFD01828, Math.min(1f, brk * 1.5f));
        for (int side = -1; side <= 1; side += 2) {
            g.pose().pushPose();
            g.pose().translate(cx + side * brk * 30, hy + brk * brk * 60, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(side * brk * 40));
            for (int a = 0; a < 18; a++) {
                double ang = Math.toRadians((side < 0 ? 95 : -85) + a * 10);
                float px = (float) Math.cos(ang) * 30, py = (float) Math.sin(ang) * 8;
                g.fill((int) px - 2, (int) py - 1, (int) px + 2, (int) py + 2, alpha(col, Math.max(0, 1 - brk * 0.5f) * fade));
            }
            g.pose().popPose();
        }
        if (t > 0.8f && t < 1.0f) g.fill(0, 0, w, h, alpha(0xFFFFE6A0, (1.0f - t) * 3f * fade));
        if (t > 1.1f) {
            float a = Math.min(1f, (t - 1.1f) / 0.6f) * fade;
            textC(g, f, "JUDGMENT", cx + 2, cy - 12, alpha(0xFF3A0006, a), 4f);
            textC(g, f, "JUDGMENT", cx, cy - 14, alpha(lerp(0xFFFFD86B, 0xFFFF3040, Math.min(1f, (t - 1.1f))), a), 4f);
            textC(g, f, "วิญญาณของคุณถูกพิพากษาแล้ว", cx, cy + 22, alpha(0xFFFFB0B0, a), 1.1f);
        }
    }

    // ================= MONSTER =================
    private void monster(GuiGraphics g, Font f, int w, int h, float t, float fade) {
        float shake = t < 0.7f ? (1 - t / 0.7f) * 6 : 0;
        Random sr = new Random(seed + (long) (t * 30));
        g.pose().pushPose();
        g.pose().translate((sr.nextFloat() - 0.5f) * shake * 2, (sr.nextFloat() - 0.5f) * shake * 2, 0);
        g.fill(-10, -10, w + 10, h + 10, alpha(0xFF0E0306, 0.78f * Math.min(1f, t / 0.3f) * fade));
        vignette(g, w, h, 0xFF3A0008, 0.9f * fade);
        float cx = w / 2f, cy = h / 2f - 10;
        // หนวดมืดจากขอบจอ
        Random r = new Random(seed);
        for (int i = 0; i < 8; i++) {
            boolean left = i % 2 == 0;
            float baseY = h * (0.15f + r.nextFloat() * 0.7f), amp = 18 + r.nextFloat() * 20, ph = r.nextFloat() * 6;
            float reach = Math.min(1f, t / 1.2f) * (w * 0.32f);
            float px = left ? -5 : w + 5, py = baseY;
            for (int s = 1; s <= 24; s++) {
                float d = reach * s / 24f;
                float nx = left ? d : w - d;
                float ny = baseY + (float) Math.sin(s * 0.45f + t * 3 + ph) * amp * (s / 24f);
                line(g, px, py, nx, ny, Math.max(1, 9 * (1 - s / 26f)), alpha(0xFF050102, 0.95f * fade));
                px = nx; py = ny;
            }
        }
        // วงเวทแดงหมุน
        g.pose().pushPose();
        g.pose().translate(cx, cy + 40, 0);
        g.pose().scale(1f, 0.45f, 1f);
        g.pose().mulPose(Axis.ZP.rotationDegrees(t * 30));
        ring(g, 0, 0, 110, 2f, alpha(0xFFFF2A3C, 0.8f * fade));
        ring(g, 0, 0, 92, 1.2f, alpha(0xFFFF2A3C, 0.6f * fade));
        for (int i = 0; i < 6; i++) {
            double a1 = Math.toRadians(i * 60), a2 = Math.toRadians(i * 60 + 120);
            line(g, (float) Math.cos(a1) * 92, (float) Math.sin(a1) * 92, (float) Math.cos(a2) * 92, (float) Math.sin(a2) * 92, 1.5f, alpha(0xFFFF2A3C, 0.6f * fade));
        }
        g.pose().popPose();
        // ลำแสง + คริสตัลแดงลอย
        float bob = (float) Math.sin(t * 3) * 5;
        g.fillGradient((int) cx - 3, (int) (cy - 20 + bob), (int) cx + 3, (int) (cy + 40), alpha(0xFFFF5A6A, 0.8f * fade), alpha(0xFFFF2A3C, 0.1f * fade));
        for (int i = 3; i > 0; i--) circle(g, cx, cy - 28 + bob, 14 + i * 7, alpha(0xFFFF2A3C, 0.07f * fade));
        g.pose().pushPose();
        g.pose().translate(cx, cy - 28 + bob, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(45 + t * 40));
        g.fill(-11, -11, 11, 11, alpha(0xFFB0102A, fade));
        g.fill(-7, -7, 7, 7, alpha(0xFFFF4A5C, fade));
        g.fill(-3, -3, 3, 3, alpha(0xFFFFD0D6, fade));
        g.pose().popPose();
        g.pose().popPose();
        // รอยกรงเล็บ (ไม่สั่นตามจอ)
        for (int i = 0; i < 3; i++) {
            float st = 0.1f + i * 0.12f;
            if (t < st) continue;
            float k = easeOut((t - st) / 0.12f);
            float x1 = w * (0.22f + i * 0.17f), y1 = h * 0.12f, x2 = x1 + w * 0.3f, y2 = h * 0.88f;
            float ex = x1 + (x2 - x1) * k, ey = y1 + (y2 - y1) * k;
            float a = Math.max(0.35f, 1 - (t - st) * 0.6f) * fade;
            line(g, x1, y1, ex, ey, 9, alpha(0xFF7A0A10, a));
            line(g, x1, y1, ex, ey, 4, alpha(0xFFFF5A3C, a));
            line(g, x1, y1, ex, ey, 1.5f, alpha(0xFFFFE0C0, a));
        }
        if (t > 1.0f) {
            float a = Math.min(1f, (t - 1.0f) / 0.6f) * fade;
            textC(g, f, "DEVOURED", w / 2f + 2, h / 2f - 66, alpha(0xFF200004, a), 4f);
            textC(g, f, "DEVOURED", w / 2f, h / 2f - 68, alpha(0xFFFF4A3C, a), 4f);
            textC(g, f, "คุณถูกกลืนกินโดยสัตว์อสูร", w / 2f, h / 2f - 32, alpha(0xFFFFB8A8, a), 1.1f);
        }
    }
}
