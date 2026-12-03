package com.example.isekaistatus.client.datapad;

import com.example.isekaistatus.client.KeyBindings;
import com.example.isekaistatus.datapad.CallManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** แถบสายเข้า/ในสาย + แจ้งเตือนข้อความ ด้านบนกลางจอ */
public final class DatapadHud implements IGuiOverlay {
    public static final DatapadHud INSTANCE = new DatapadHud();

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        Font f = mc.font;
        int y = 6;
        long now = System.currentTimeMillis();
        if (DatapadClient.callState != CallManager.IDLE) {
            String acc = KeyBindings.CALL_ACCEPT_KEY.getTranslatedKeyMessage().getString();
            String end = KeyBindings.CALL_END_KEY.getTranslatedKeyMessage().getString();
            String line1, line2;
            int accent;
            switch (DatapadClient.callState) {
                case CallManager.INCOMING -> { line1 = "สายเข้า  " + DatapadClient.callName; line2 = "[" + acc + "] รับสาย    [" + end + "] ปฏิเสธ"; accent = 0xFF55E08A; }
                case CallManager.OUTGOING -> { line1 = "กำลังโทรหา " + DatapadClient.callName + dots(now); line2 = "[" + end + "] ยกเลิก"; accent = 0xFF4FC3F7; }
                default -> { line1 = "● ในสาย  " + DatapadClient.callName + "   " + DatapadScreen.duration(now - DatapadClient.callStart); line2 = "[" + end + "] วางสาย"; accent = 0xFF55E08A; }
            }
            int w = Math.max(f.width(line1), f.width(line2)) + 30;
            int x = sw / 2 - w / 2;
            float pulse = DatapadClient.callState == CallManager.INCOMING ? 0.5f + 0.5f * (float) Math.sin(now / 150.0) : 1f;
            g.fill(x, y, x + w, y + 28, 0xD00B1622);
            g.fill(x, y, x + 3, y + 28, accent);
            int a = (int) (90 + 120 * pulse);
            g.fill(x, y + 27, x + w, y + 28, (a << 24) | (accent & 0xFFFFFF));
            g.drawString(f, line1, x + 10, y + 4, 0xFFE4F6FF, false);
            g.drawString(f, line2, x + 10, y + 16, 0xFF7F9BB8, false);
            y += 34;
        }
        for (DatapadClient.Toast t : DatapadClient.TOASTS) {
            float age = (now - t.at()) / 1000f;
            float alpha = age < 0.25f ? age / 0.25f : age > 4.4f ? Math.max(0, (5f - age) / 0.6f) : 1f;
            if (alpha <= 0.02f) continue;
            String body = t.body().length() > 60 ? t.body().substring(0, 58) + "…" : t.body();
            int w = Math.max(f.width(t.title()), f.width(body)) + 34;
            int x = sw / 2 - w / 2;
            int ai = (int) (alpha * 220);
            g.fill(x, y, x + w, y + 24, (ai << 24) | 0x0B1622);
            int accent = t.type() == 2 ? 0xE1306C : t.type() == 3 ? 0xFFE066 : 0x4FC3F7;
            g.fill(x, y, x + 3, y + 24, ((int) (alpha * 255) << 24) | accent);
            g.fill(x + 8, y + 7, x + 18, y + 17, ((int) (alpha * 255) << 24) | accent);
            int ta = Math.max(4, (int) (alpha * 255)) << 24;
            g.drawString(f, t.title(), x + 23, y + 3, ta | 0xE4F6FF, false);
            g.drawString(f, body, x + 23, y + 13, ta | 0x9FB8D0, false);
            y += 28;
        }
    }

    private static String dots(long now) {
        return ".".repeat((int) (now / 400 % 4));
    }
}
