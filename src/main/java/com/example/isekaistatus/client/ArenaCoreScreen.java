package com.example.isekaistatus.client;

import com.example.isekaistatus.network.CoreConfigS2CPacket;
import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.network.PhoneActionC2SPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * หน้าตั้งค่า Arena Core (ย่อ + คลิกขวา)
 *  - ตั้งชื่อ / รัศมี / ความสูง ได้อิสระ แล้วบันทึกลงไอเทม (ใช้ตอนโยนครั้งต่อไป)
 *  - ถ้ายืนอยู่ในสนาม: แก้ขนาดสนามนั้นทันที หรือลบสนามนั้น
 */
public class ArenaCoreScreen extends Screen {
    private static final int ICE = 0xFFB8ECFF, SKY = 0xFF4FC3F7;

    private final CoreConfigS2CPacket info;
    private String name;
    private int radius, height, presetIdx;
    private int pw, ph, left, top;
    private final List<Object[]> texts = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();

    public ArenaCoreScreen(CoreConfigS2CPacket info) {
        super(Component.literal("Arena Core"));
        this.info = info;
        this.name = info.name;
        this.radius = info.hereName.isEmpty() ? info.radius : info.hereRadius;
        this.height = info.hereName.isEmpty() ? info.height : info.hereHeight;
        this.presetIdx = 0;
        for (int i = 0; i < info.presets.size(); i++) if (info.presets.get(i)[0].equals(info.preset)) presetIdx = i + 1;
    }

    private void send(String action, String a, int n1, int n2) {
        ModMessages.sendToServer(new PhoneActionC2SPacket(action, a, presetId(), n1, n2));
    }

    private String presetId() {
        return presetIdx <= 0 || presetIdx > info.presets.size() ? "none" : info.presets.get(presetIdx - 1)[0];
    }

    private String presetName() {
        return presetIdx <= 0 || presetIdx > info.presets.size() ? "ไม่มี" : info.presets.get(presetIdx - 1)[1];
    }

    private void text(int x, int y, String s) {
        texts.add(new Object[]{x, y, s});
    }

    private FlatButton btn(int x, int y, int w, int h, String label, FlatButton.Style st, Runnable r) {
        return addRenderableWidget(new FlatButton(x, y, w, h, label, st, b -> r.run()));
    }

    private boolean compact;
    private int cardH = 120;

    @Override
    protected void init() {
        pw = 270;
        boolean here = !info.hereName.isEmpty();
        // คำนวณความสูงตามเนื้อหาจริง ให้พอดีจอทุกขนาด GUI
        int full = 30 + 34 + 40 + 20 + 16 + 26 + (here ? 37 : 0) + 6;
        compact = full + 8 > height;
        int row = compact ? 18 : 20;
        ph = compact ? 26 + 30 + row * 3 + 24 + (here ? 34 : 0) + 6 : full;
        left = (width - pw) / 2;
        top = Math.max(2, (height - ph) / 2);
        cardH = Math.min(120, ph - 42);
        texts.clear();
        int x = left + 80, w = pw - 92, y = top + (compact ? 26 : 30);

        if (!compact) text(x, y, "§7ชื่อสนาม §8(เว้นว่าง = อัตโนมัติ)");
        EditBox box = new EditBox(font, x, compact ? y : y + 11, w, 16, Component.literal("name"));
        box.setMaxLength(16);
        box.setValue(name);
        box.setResponder(v -> name = v);
        box.setHint(Component.literal("ชื่อสนาม (เว้นว่าง = อัตโนมัติ)"));
        addRenderableWidget(box);
        y += compact ? 20 : 34;
        y = stepper(x, y, w, "รัศมี", radius, 2, 128, v -> radius = v) - 20 + row;
        y = stepper(x, y, w, "ความสูง", height, 3, 256, v -> height = v) - 20 + row;
        text(x, y + 4, "§7สิ่งปลูกสร้าง");
        int total = info.presets.size() + 1;
        int bx = x + 48;
        btn(bx, y, 18, 16, "‹", FlatButton.Style.NORMAL, () -> { presetIdx = (presetIdx + total - 1) % total; rebuildWidgets(); });
        String pn = font.plainSubstrByWidth(presetName(), w - 48 - 44);
        text(bx + 20 + (w - 48 - 40) / 2 - font.width(pn) / 2, y + 4, (presetIdx == 0 ? "§8" : "§b§l") + pn);
        btn(x + w - 18, y, 18, 16, "›", FlatButton.Style.NORMAL, () -> { presetIdx = (presetIdx + 1) % total; rebuildWidgets(); });
        y += row;
        if (!compact) {
            text(x, y + 2, "§8ขนาดสนาม " + (radius * 2 + 1) + " × " + (radius * 2 + 1) + " บล็อก");
            y += 16;
        }
        btn(x, y, w, 18, "บันทึก (ใช้ตอนโยน)", FlatButton.Style.PRIMARY, () -> {
            send("core_save", name, radius, height);
            onClose();
        });
        y += compact ? 24 : 26;

        if (here) {
            text(left + 12, y, "§l§b✦ คุณยืนอยู่ในสนาม §f" + info.hereName);
            y += compact ? 11 : 13;
            btn(left + 12, y, (pw - 30) / 2, 18, "แก้สนามนี้เป็นค่าด้านบน", FlatButton.Style.NORMAL, () -> {
                send("core_apply", info.hereName, radius, height);
                onClose();
            });
            btn(left + 18 + (pw - 30) / 2, y, (pw - 30) / 2, 18, "ลบสนามนี้", FlatButton.Style.DANGER, () -> {
                send("core_remove", info.hereName, 0, 0);
                onClose();
            });
        }
    }

    private int stepper(int x, int y, int w, String label, int value, int min, int max, java.util.function.IntConsumer set) {
        text(x, y + 4, "§7" + label);
        int bx = x + 48;
        btn(bx, y, 20, 16, "-5", FlatButton.Style.GHOST, () -> { set.accept(Math.max(min, value - 5)); rebuildWidgets(); });
        btn(bx + 22, y, 16, 16, "−", FlatButton.Style.NORMAL, () -> { set.accept(Math.max(min, value - 1)); rebuildWidgets(); });
        String v = String.valueOf(value);
        text(bx + 40 + (w - 48 - 40 - 40) / 2 - font.width(v) / 2, y + 4, "§f§l" + v);
        btn(x + w - 38, y, 16, 16, "+", FlatButton.Style.NORMAL, () -> { set.accept(Math.min(max, value + 1)); rebuildWidgets(); });
        btn(x + w - 20, y, 20, 16, "+5", FlatButton.Style.GHOST, () -> { set.accept(Math.min(max, value + 5)); rebuildWidgets(); });
        return y + 20;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        UiTheme.panel(g, font, left, top, pw, ph, "⬡ ARENA CORE", openedAt);
        UiTheme.card(g, left + 10, top + 32, 60, cardH);

        // โมเดล Core หมุนโชว์ด้านซ้าย
        float t = (minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0) + pt;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(left + 40, top + 32 + cardH / 2f, 100);
        ps.scale(46, -46, 46);
        ps.mulPose(Axis.XP.rotationDegrees(25));
        ps.mulPose(Axis.YP.rotationDegrees(t * 1.5f));
        ps.translate(0, -0.3, 0);
        com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
        HexCoreModel.render(ps, g.bufferSource(), LightTexture.FULL_BRIGHT, t, 1.6f, 0.4f, 1f);
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        ps.popPose();

        super.render(g, mouseX, mouseY, pt);
        for (Object[] tx : texts) g.drawString(font, (String) tx[2], (int) tx[0], (int) tx[1], ICE, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
