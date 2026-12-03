package com.example.isekaistatus.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * ธีม UI ไซไฟ ฟ้า-น้ำเงิน ใช้ร่วมกันทุกหน้าจอของ mod
 * แผงมุมตัด + เรืองแสงรอบ + วงเล็บมุมสีฟ้าเลื่อนเข้าตอนเปิด + แถบหัวข้อมีแสงวิ่ง + เส้นสแกนจางๆ
 */
public final class UiTheme {
    public static final int TEXT = 0xFFE4F6FF, MUTED = 0xFF7F9BB8, ICE = 0xFFB8ECFF, SKY = 0xFF4FC3F7, GOLD = 0xFFFFE066;
    private static final int CUT = 8;

    public static float openProgress(long openedAt) {
        return Mth.clamp((System.currentTimeMillis() - openedAt) / 320f, 0f, 1f);
    }

    /** วาดแผงหลัก (เรียกก่อน super.render) */
    public static void panel(GuiGraphics g, Font font, int x, int y, int w, int h, String title, long openedAt) {
        float p = openProgress(openedAt);
        float e = 1f - (1f - p) * (1f - p) * (1f - p);
        RenderSystem.enableBlend();

        // เรืองแสงรอบแผง
        cut(g, x - 5, y - 5, w + 10, h + 10, CUT + 4, argb(0.18f * e, 0x1E7FE0));
        cut(g, x - 2, y - 2, w + 4, h + 4, CUT + 1, argb(0.35f * e, 0x2A8FF0));
        // ตัวแผง
        cut(g, x, y, w, h, CUT, 0xF20A1830);
        g.fillGradient(x + 2, y + CUT, x + w - 2, y + h / 2, 0x2A4FC3F7, 0x004FC3F7);
        // ขอบ
        cutOutline(g, x, y, w, h, CUT, 0xFF2E7FC4);
        // เส้นสแกน
        for (int yy = y + 30; yy < y + h - 6; yy += 4) g.fill(x + 3, yy, x + w - 3, yy + 1, 0x064FC3F7);

        // วงเล็บมุม (เลื่อนเข้ามาตอนเปิด)
        int off = (int) ((1f - e) * 12f), L = 14;
        int c = argb(Math.max(0.2f, e), 0x7FDBFF);
        bracket(g, x - 3 - off, y - 3 - off, L, c, 1, 1);
        bracket(g, x + w + 2 + off, y - 3 - off, L, c, -1, 1);
        bracket(g, x - 3 - off, y + h + 2 + off, L, c, 1, -1);
        bracket(g, x + w + 2 + off, y + h + 2 + off, L, c, -1, -1);

        // หัวข้อ
        g.fillGradient(x + CUT, y + 6, x + w - CUT, y + 24, 0x664FC3F7, 0x224FC3F7);
        g.drawString(font, "§l" + title, x + CUT + 6, y + 11, 0xFFFFFFFF, false);
        for (int i = 0; i < 3; i++) g.fill(x + w - CUT - 8 - i * 7, y + 12, x + w - CUT - 3 - i * 7, y + 18, argb(0.4f + 0.2f * i, 0x7FDBFF));
        // แสงวิ่งบนเส้นใต้หัวข้อ
        g.fill(x + CUT, y + 25, x + w - CUT, y + 26, 0x664FC3F7);
        float sweep = (System.currentTimeMillis() % 2400) / 2400f;
        int sx = x + CUT + (int) ((w - CUT * 2 - 40) * sweep);
        g.fillGradient(sx, y + 25, sx + 40, y + 26, 0xFFE8FBFF, 0xFFE8FBFF);
        RenderSystem.disableBlend();
    }

    /** หัวข้อย่อยในแผง */
    public static void section(GuiGraphics g, Font font, int x, int y, int w, String label) {
        g.fill(x, y + 3, x + 3, y + 6, SKY);
        g.drawString(font, label, x + 6, y, ICE, false);
        int tx = x + 10 + font.width(label);
        if (tx < x + w) g.fill(tx, y + 4, x + w, y + 5, 0x443D7DB8);
    }

    /** กล่องการ์ดจางๆ */
    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0x55132C4D);
        g.renderOutline(x, y, w, h, 0x443D7DB8);
    }

    private static void cut(GuiGraphics g, int x, int y, int w, int h, int c, int color) {
        for (int i = 0; i < c; i++) {
            g.fill(x + c - i, y + i, x + w - c + i, y + i + 1, color);
            g.fill(x + c - i, y + h - i - 1, x + w - c + i, y + h - i, color);
        }
        g.fill(x, y + c, x + w, y + h - c, color);
    }

    private static void cutOutline(GuiGraphics g, int x, int y, int w, int h, int c, int color) {
        g.fill(x + c, y, x + w - c, y + 1, color);
        g.fill(x + c, y + h - 1, x + w - c, y + h, color);
        g.fill(x, y + c, x + 1, y + h - c, color);
        g.fill(x + w - 1, y + c, x + w, y + h - c, color);
        for (int i = 0; i < c; i++) {
            g.fill(x + c - i - 1, y + i, x + c - i, y + i + 1, color);
            g.fill(x + w - c + i, y + i, x + w - c + i + 1, y + i + 1, color);
            g.fill(x + c - i - 1, y + h - i - 1, x + c - i, y + h - i, color);
            g.fill(x + w - c + i, y + h - i - 1, x + w - c + i + 1, y + h - i, color);
        }
    }

    private static void bracket(GuiGraphics g, int x, int y, int len, int color, int dx, int dy) {
        int hx0 = Math.min(x, x + dx * len), hx1 = Math.max(x, x + dx * len) + 1;
        int hy0 = dy > 0 ? y : y - 1;
        g.fill(hx0, hy0, hx1, hy0 + 2, color);
        int vy0 = Math.min(y, y + dy * len), vy1 = Math.max(y, y + dy * len) + 1;
        int vx0 = dx > 0 ? x : x - 1;
        g.fill(vx0, vy0, vx0 + 2, vy1, color);
    }

    public static int argb(float a, int rgb) {
        return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private UiTheme() {}
}
