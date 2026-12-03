package com.example.isekaistatus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** ปุ่มแบน ธีมฟ้า-น้ำเงิน (แทนปุ่มหินของ Minecraft) */
public class FlatButton extends Button {
    public enum Style { PRIMARY, NORMAL, DANGER, GHOST }

    private final Style style;

    public FlatButton(int x, int y, int w, int h, String label, Style style, OnPress onPress) {
        super(x, y, w, h, Component.literal(label), onPress, DEFAULT_NARRATION);
        this.style = style;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean hover = isHoveredOrFocused() && active;
        int top, bottom, border, text;
        switch (style) {
            case PRIMARY -> { top = 0xFF39B6F0; bottom = 0xFF1E7FD0; border = 0xFF9BE3FF; text = 0xFFFFFFFF; }
            case DANGER -> { top = 0xFF7A2236; bottom = 0xFF4E1424; border = 0xFFFF7A8E; text = 0xFFFFD6DD; }
            case GHOST -> { top = 0x00000000; bottom = 0x00000000; border = 0xFF3C6E9E; text = 0xFFB8ECFF; }
            default -> { top = 0xFF1C3D66; bottom = 0xFF132C4D; border = 0xFF3D7DB8; text = 0xFFE4F6FF; }
        }
        if (hover) {
            top = brighten(top);
            bottom = brighten(bottom);
            border = 0xFFFFFFFF;
        }
        if (!active) {
            top = 0xFF1A2536; bottom = 0xFF141D2B; border = 0xFF2A3A50; text = 0xFF5D6E85;
        }
        // มุมมน 1px
        g.fillGradient(x + 1, y, x + w - 1, y + h, top, bottom);
        g.fill(x, y + 1, x + 1, y + h - 1, bottom);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, bottom);
        g.fill(x + 1, y, x + w - 1, y + 1, border);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + 1, y + h - 1, border);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
        var font = Minecraft.getInstance().font;
        g.drawCenteredString(font, getMessage(), x + w / 2, y + (h - 8) / 2, text);
    }

    private static int brighten(int c) {
        int a = c >>> 24, r = Math.min(255, ((c >> 16) & 255) + 28), gg = Math.min(255, ((c >> 8) & 255) + 28), b = Math.min(255, (c & 255) + 28);
        return (a << 24) | (r << 16) | (gg << 8) | b;
    }
}
