package com.example.isekaistatus.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * ปุ่ม Counter Burst ที่เด้งขึ้นมาข้าง hotbar เมื่อมีชาร์จ
 * ได้ชาร์จใหม่: ปุ่มเด้งขยาย + วงแสงกระจาย / มีชาร์จค้าง: เรืองเต้นเบาๆ
 */
public final class BurstHud implements IGuiOverlay {
    public static final BurstHud INSTANCE = new BurstHud();

    private static int charges = 0;
    private static long gainedAt = -1;

    public static void setCharges(int n, boolean gained) {
        charges = n;
        if (gained) {
            gainedAt = System.currentTimeMillis();
            var mc = Minecraft.getInstance();
            if (mc.player != null) {
                String key = KeyBindings.BURST_KEY.getTranslatedKeyMessage().getString();
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§b⚡ COUNTER BURST พร้อมใช้! §fกด §e[" + key + "]"), true);
            }
        }
    }

    public static int charges() {
        return charges;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (charges <= 0 || mc.player == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        float pop = gainedAt > 0 ? Mth.clamp((now - gainedAt) / 450f, 0f, 1f) : 1f;
        float bounce = pop < 1f ? 1f + 0.5f * (float) Math.sin(pop * Math.PI) : 1f;
        float pulse = 0.75f + 0.25f * (float) Math.sin(now / 220.0);

        int cx = sw / 2 + 91 + 26, cy = sh - 22;
        RenderSystem.enableBlend();

        // วงแสงกระจายตอนได้ชาร์จ
        if (pop < 1f) {
            int rr = (int) (14 + pop * 26);
            hex(g, cx, cy, rr, ((int) ((1f - pop) * 160) << 24) | 0x7FDBFF, true);
        }
        int r = (int) (13 * bounce);
        hex(g, cx, cy, r + 2, ((int) (200 * pulse) << 24) | 0x4FC3F7, false);
        hex(g, cx, cy, r, 0xE0102A4C, false);
        hex(g, cx, cy, r - 3, ((int) (120 * pulse) << 24) | 0x2A7BFF, false);

        Font font = mc.font;
        g.drawCenteredString(font, "§l⚡", cx, cy - 5, 0xFFE8FBFF);
        String key = KeyBindings.BURST_KEY.getTranslatedKeyMessage().getString();
        if (key.length() > 4) key = key.substring(0, 4);
        g.fill(cx - font.width(key) / 2 - 3, cy + r - 2, cx + font.width(key) / 2 + 3, cy + r + 8, 0xE0071426);
        g.drawCenteredString(font, key, cx, cy + r - 1, 0xFFFFE066);
        if (charges > 1) g.drawString(font, "x" + charges, cx + r - 2, cy - r, 0xFFB8ECFF, true);
        RenderSystem.disableBlend();
    }

    /** หกเหลี่ยมยอดแหลม วาดด้วยเส้นแนวนอน (outlineOnly = วาดแค่ขอบ) */
    private static void hex(GuiGraphics g, int cx, int cy, int r, int color, boolean outlineOnly) {
        float h = r * 0.866f;
        for (int dy = -r; dy <= r; dy++) {
            float t = Math.abs(dy) / (float) r;
            float half = t <= 0.5f ? h : h * (1f - t) * 2f;
            int hw = Math.round(half);
            if (hw <= 0) continue;
            if (outlineOnly) {
                g.fill(cx - hw, cy + dy, cx - hw + 2, cy + dy + 1, color);
                g.fill(cx + hw - 2, cy + dy, cx + hw, cy + dy + 1, color);
            } else {
                g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, color);
            }
        }
    }
}
