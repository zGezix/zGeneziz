package com.example.isekaistatus.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * หน้าต่างสถานะแบบ HUD ด้านขวาของจอ (สไตล์ SAO) — ดูอย่างเดียว ไม่มีอัปเกรด
 * ผู้เล่นยังเดิน/ต่อสู้ได้ขณะเปิด
 *
 * แอนิเมชันเปิด (ตามภาพร่าง):
 *  1) จุดสี่เหลี่ยมเล็ก ยืดออกซ้าย-ขวา  2) กลายเป็นเส้นบาง ยืดขึ้น-ลง  3) เป็นหน้าต่างเต็ม แล้วข้อความค่อยๆ ปรากฏ
 * ปิด: เล่นย้อนกลับ
 */
public final class StatusOverlay implements IGuiOverlay {
    public static final StatusOverlay INSTANCE = new StatusOverlay();

    private static final int W = 196, H = 214, MARGIN = 14;
    private static final float OPEN_MS = 560f, CLOSE_MS = 340f;

    // สีธีมเดิมของ mod (น้ำเงินเข้ม + ฟ้า cyan)
    private static final int BG = 0x0A192F, CYAN = 0x00E5FF;

    private static boolean target = false;
    private static float fromProgress = 0f;
    private static long changedAt = 0L;
    private static long autoCloseAt = -1L;

    public static void toggle() {
        setTarget(!target);
        autoCloseAt = -1L;
    }

    /** เปิดหน้าต่าง; autoCloseMs > 0 = ปิดเองหลังเวลานี้ */
    public static void open(long autoCloseMs) {
        setTarget(true);
        autoCloseAt = autoCloseMs > 0 ? System.currentTimeMillis() + autoCloseMs : -1L;
    }

    private static void setTarget(boolean open) {
        if (target == open) return;
        fromProgress = progress(System.currentTimeMillis());
        changedAt = System.currentTimeMillis();
        target = open;
    }

    private static float progress(long now) {
        float dt = now - changedAt;
        float p = target ? fromProgress + dt / OPEN_MS : fromProgress - dt / CLOSE_MS;
        return Mth.clamp(p, 0f, 1f);
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private static int argb(float alpha, int rgb) {
        int a = Mth.clamp((int) (alpha * 255f), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;

        long now = System.currentTimeMillis();
        if (autoCloseAt > 0 && now >= autoCloseAt) {
            autoCloseAt = -1L;
            setTarget(false);
        }
        float p = progress(now);
        if (p <= 0f) return;

        // ---- คำนวณขนาดตามเฟส ----
        float a = easeOut(p / 0.30f);            // เฟส 1: ยืดกว้าง
        float b = easeOut((p - 0.30f) / 0.40f);  // เฟส 2: ยืดสูง
        float c = Mth.clamp((p - 0.70f) / 0.30f, 0f, 1f); // เฟส 3: เนื้อหาโผล่

        int w = (int) Mth.lerp(a, 6, W);
        int h = (int) (b > 0 ? Mth.lerp(b, 3, H) : Mth.lerp(a, 6, 3));
        int cx = screenWidth - MARGIN - W / 2;
        int cy = screenHeight / 2;
        int x0 = cx - w / 2, y0 = cy - h / 2, x1 = x0 + w, y1 = y0 + h;

        RenderSystem.enableBlend();

        // ---- กรอบ ----
        float glow = 1f - c * 0.5f; // ช่วงกำลังเปิด ขอบจะสว่างกว่า
        g.fill(x0, y0, x1, y1, argb(0.82f, BG));
        g.renderOutline(x0, y0, w, h, argb(glow, b < 1f ? 0xBFFBFF : CYAN));
        if (w > 8 && h > 8) g.renderOutline(x0 + 3, y0 + 3, w - 6, h - 6, argb(0.53f, CYAN));
        if (b < 1f && p < 0.7f) { // เส้นแสงตรงกลางตอนยืด
            g.fill(x0, cy - 1, x1, cy + 1, argb(0.9f * (1f - b), 0xFFFFFF));
        }

        // ลูกศรชี้ไปทางตัวละคร (แบบเมนู SAO) อยู่ขอบซ้ายของหน้าต่าง
        if (c > 0f) {
            for (int i = 0; i < 6; i++) {
                g.fill(x0 - 6 + i, cy - (6 - i), x0 - 5 + i, cy + (6 - i), argb(0.85f * c, CYAN));
            }
        }

        if (c < 0.05f) {
            RenderSystem.disableBlend();
            return;
        }

        drawContent(g, mc, player, x0, y0, c);
        RenderSystem.disableBlend();
    }

    private void drawContent(GuiGraphics g, Minecraft mc, LocalPlayer player, int left, int top, float alpha) {
        Font font = mc.font;
        int right = left + W;
        int white = argb(alpha, 0xFFFFFF), gray = argb(alpha, 0x9FB3C8);

        // หัวข้อ
        g.fill(left + 10, top + 9, right - 10, top + 25, argb(0.4f * alpha, CYAN));
        g.drawCenteredString(font, "§l[ STATUS ]", left + W / 2, top + 13, argb(alpha, 0x7FF6FF));

        // รูปหน้า + ชื่อ + เลเวล
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        PlayerFaceRenderer.draw(g, player.getSkinTextureLocation(), left + 14, top + 32, 24);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        g.renderOutline(left + 13, top + 31, 26, 26, argb(0.8f * alpha, CYAN));

        g.drawString(font, player.getName().getString(), left + 46, top + 33, argb(alpha, 0xFFE066), false);
        g.drawString(font, "LV. " + player.experienceLevel, left + 46, top + 46, argb(alpha, 0x7CFC8A), false);
        g.drawString(font, "RACE: HUMAN", right - 14 - font.width("RACE: HUMAN"), top + 46, gray, false);

        g.fill(left + 14, top + 63, right - 14, top + 64, argb(0.53f * alpha, CYAN));

        // แถบ HP / FOOD / EXP
        float hp = player.getHealth(), maxHp = player.getMaxHealth();
        bar(g, font, left, right, top + 70, "HP", String.format("%.0f / %.0f", hp, maxHp), hp / Math.max(1f, maxHp), 0xFF4D5E, alpha);
        int food = player.getFoodData().getFoodLevel();
        bar(g, font, left, right, top + 93, "FOOD", food + " / 20", food / 20f, 0xFFA040, alpha);
        bar(g, font, left, right, top + 116, "EXP", Math.round(player.experienceProgress * 100) + "%", player.experienceProgress, 0x7CFC8A, alpha);

        g.fill(left + 14, top + 139, right - 14, top + 140, argb(0.53f * alpha, CYAN));

        // ค่าสถานะจริงของตัวละคร (ดูอย่างเดียว)
        double atk = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int def = player.getArmorValue();
        double spd = player.getAttributeValue(Attributes.MOVEMENT_SPEED) / 0.1 * 100.0;
        int mid = left + W / 2 + 4;
        stat(g, font, left + 18, top + 147, "ATK", String.format("%.1f", atk), 0xFF6B6B, alpha);
        stat(g, font, mid, top + 147, "DEF", String.valueOf(def), 0x8AB4FF, alpha);
        stat(g, font, left + 18, top + 161, "SPD", String.format("%.0f%%", spd), 0x7FF6FF, alpha);

        String teamName = "-";
        int teamColor = 0xFFFFFF;
        if (mc.level != null) {
            PlayerTeam team = mc.level.getScoreboard().getPlayersTeam(player.getScoreboardName());
            if (team != null) {
                teamName = team.getDisplayName().getString();
                Integer col = team.getColor().getColor();
                if (col != null) teamColor = col;
            }
        }
        stat(g, font, mid, top + 161, "TEAM", trim(font, teamName, right - 14 - mid - 32), teamColor, alpha);

        g.fill(left + 14, top + 176, right - 14, top + 177, argb(0.53f * alpha, CYAN));
        String world = mc.level != null ? mc.level.dimension().location().getPath().toUpperCase() : "?";
        g.drawString(font, "WORLD", left + 18, top + 183, gray, false);
        g.drawString(font, trim(font, world, W - 80), left + 60, top + 183, white, false);
        g.drawString(font, "POS", left + 18, top + 196, gray, false);
        g.drawString(font, player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ(), left + 60, top + 196, white, false);
    }

    private static void bar(GuiGraphics g, Font font, int left, int right, int y, String label, String value, float ratio, int color, float alpha) {
        g.drawString(font, label, left + 18, y, argb(alpha, 0x9FB3C8), false);
        g.drawString(font, value, right - 18 - font.width(value), y, argb(alpha, 0xFFFFFF), false);
        int bx0 = left + 18, bx1 = right - 18, by = y + 11;
        g.fill(bx0, by, bx1, by + 5, argb(0.6f * alpha, 0x000000));
        int fillTo = bx0 + (int) ((bx1 - bx0) * Mth.clamp(ratio, 0f, 1f));
        g.fill(bx0, by, fillTo, by + 5, argb(alpha, color));
        g.fill(bx0, by, fillTo, by + 1, argb(0.5f * alpha, 0xFFFFFF));
    }

    private static void stat(GuiGraphics g, Font font, int x, int y, String label, String value, int color, float alpha) {
        g.drawString(font, label, x, y, argb(alpha, 0x9FB3C8), false);
        g.drawString(font, value, x + 32, y, argb(alpha, color), false);
    }

    private static String trim(Font font, String s, int maxWidth) {
        if (font.width(s) <= maxWidth) return s;
        return font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("..."))) + "...";
    }
}
