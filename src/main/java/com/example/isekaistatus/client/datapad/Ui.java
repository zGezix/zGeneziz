package com.example.isekaistatus.client.datapad;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** ชุดวาดรูปทรงของ Celestix OS: มุมโค้ง, ไล่สี, วงกลม, วงแหวน, ไอคอน */
public final class Ui {
    public static final int BG_TOP = 0xFF0B1628, BG_BOT = 0xFF04080F;
    public static final int CARD = 0xCC101C2C, CARD_HI = 0xE0172A40, LINE = 0x334FC3F7;
    public static final int TEXT = 0xFFEAF4FF, SUB = 0xFF8FA6BF, DIM = 0xFF5C7189;
    public static final int CYAN = 0xFF4FC3F7, ICE = 0xFFB8ECFF, GREEN = 0xFF3DDC84, RED = 0xFFFF5470, PINK = 0xFFE1306C, VIOLET = 0xFF9C7BFF, AMBER = 0xFFFFB547;

    public static void rrect(GuiGraphics g, int x, int y, int w, int h, int r, int col) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        g.fill(x + r, y, x + w - r, y + h, col);
        if (r == 0) return;
        g.fill(x, y + r, x + r, y + h - r, col);
        g.fill(x + w - r, y + r, x + w, y + h - r, col);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int dx = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(x + dx, y + i, x + r, y + i + 1, col);
            g.fill(x + w - r, y + i, x + w - dx, y + i + 1, col);
            g.fill(x + dx, y + h - 1 - i, x + r, y + h - i, col);
            g.fill(x + w - r, y + h - 1 - i, x + w - dx, y + h - i, col);
        }
    }

    /** สี่เหลี่ยมมุมโค้งไล่สีบนลงล่าง (วาดทีละแถว ใช้กับของเล็ก) */
    public static void rgrad(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bot) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < h; i++) {
            int inset = 0;
            if (i < r || i >= h - r) {
                double dy = (i < r ? r - i : i - (h - r) + 1) - 0.5;
                inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            }
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, lerp(top, bot, h <= 1 ? 0 : i / (float) (h - 1)));
        }
    }

    /** ไล่สีแนวทแยง (ซ้ายบน → ขวาล่าง) สำหรับไอคอน */
    public static void rdiag(GuiGraphics g, int x, int y, int w, int h, int r, int a, int b) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < h; i++) {
            int inset = 0;
            if (i < r || i >= h - r) {
                double dy = (i < r ? r - i : i - (h - r) + 1) - 0.5;
                inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            }
            int x0 = x + inset, x1 = x + w - inset;
            int steps = 4;
            for (int s = 0; s < steps; s++) {
                int sx0 = x0 + (x1 - x0) * s / steps, sx1 = x0 + (x1 - x0) * (s + 1) / steps;
                float t = ((sx0 - x) / (float) w + i / (float) h) / 2f;
                g.fill(sx0, y + i, sx1, y + i + 1, lerp(a, b, t));
            }
        }
    }

    public static void circle(GuiGraphics g, float cx, float cy, float r, int col) {
        for (int dy = (int) Math.floor(-r); dy <= Math.ceil(r); dy++) {
            double hw = Math.sqrt(Math.max(0, r * r - (dy + 0.5) * (dy + 0.5)));
            if (hw <= 0) continue;
            g.fill(Math.round(cx - (float) hw), (int) cy + dy, Math.round(cx + (float) hw), (int) cy + dy + 1, col);
        }
    }

    public static void ring(GuiGraphics g, float cx, float cy, float r, float t, int col) {
        for (int dy = (int) Math.floor(-r); dy <= Math.ceil(r); dy++) {
            double yy = dy + 0.5;
            double outer = Math.sqrt(Math.max(0, r * r - yy * yy));
            double ir = r - t;
            double inner = Math.abs(yy) < ir ? Math.sqrt(ir * ir - yy * yy) : 0;
            if (outer <= 0) continue;
            int y = (int) cy + dy;
            if (inner <= 0) g.fill(Math.round(cx - (float) outer), y, Math.round(cx + (float) outer), y + 1, col);
            else {
                g.fill(Math.round(cx - (float) outer), y, Math.round(cx - (float) inner), y + 1, col);
                g.fill(Math.round(cx + (float) inner), y, Math.round(cx + (float) outer), y + 1, col);
            }
        }
    }

    /** วงแหวนไล่สี (สตอรี่ IG) */
    public static void gradRing(GuiGraphics g, float cx, float cy, float r, float t, int a, int b) {
        for (int dy = (int) Math.floor(-r); dy <= Math.ceil(r); dy++) {
            double yy = dy + 0.5;
            double outer = Math.sqrt(Math.max(0, r * r - yy * yy));
            double ir = r - t;
            double inner = Math.abs(yy) < ir ? Math.sqrt(ir * ir - yy * yy) : 0;
            if (outer <= 0) continue;
            int col = lerp(a, b, (float) ((dy + r) / (2 * r)));
            int y = (int) cy + dy;
            if (inner <= 0) g.fill(Math.round(cx - (float) outer), y, Math.round(cx + (float) outer), y + 1, col);
            else {
                g.fill(Math.round(cx - (float) outer), y, Math.round(cx - (float) inner), y + 1, col);
                g.fill(Math.round(cx + (float) inner), y, Math.round(cx + (float) outer), y + 1, col);
            }
        }
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static int alpha(int col, float a) {
        return ((int) (Math.max(0, Math.min(1, a)) * (col >>> 24)) << 24) | (col & 0xFFFFFF);
    }

    public static void text(GuiGraphics g, Font f, String s, float x, float y, int col, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(f, s, 0, 0, col, false);
        g.pose().popPose();
    }

    public static void textC(GuiGraphics g, Font f, String s, float cx, float y, int col, float scale) {
        text(g, f, s, cx - f.width(s) * scale / 2f, y, col, scale);
    }

    public static String fit(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        while (s.length() > 1 && f.width(s + "…") > w) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    /** ดาว 4 แฉกโลโก้ Celestix */
    public static void star(GuiGraphics g, float cx, float cy, float r, int col) {
        for (int i = (int) -r; i <= r; i++) {
            float k = 1f - Math.abs(i) / r;
            int hw = Math.max(1, Math.round(r * 0.22f * k * k + 0.5f));
            g.fill(Math.round(cx) - hw, Math.round(cy) + i, Math.round(cx) + hw, Math.round(cy) + i + 1, col);
            g.fill(Math.round(cx) + i, Math.round(cy) - hw, Math.round(cx) + i + 1, Math.round(cy) + hw, col);
        }
        circle(g, cx, cy, r * 0.2f, 0xFFFFFFFF);
    }

    private Ui() {}
}
