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
    private int radius, height;
    private int pw, ph, left, top;
    private final List<Object[]> texts = new ArrayList<>();

    public ArenaCoreScreen(CoreConfigS2CPacket info) {
        super(Component.literal("Arena Core"));
        this.info = info;
        this.name = info.name;
        this.radius = info.hereName.isEmpty() ? info.radius : info.hereRadius;
        this.height = info.hereName.isEmpty() ? info.height : info.hereHeight;
    }

    private void send(String action, String a, int n1, int n2) {
        ModMessages.sendToServer(new PhoneActionC2SPacket(action, a, "", n1, n2));
    }

    private void text(int x, int y, String s) {
        texts.add(new Object[]{x, y, s});
    }

    private FlatButton btn(int x, int y, int w, int h, String label, FlatButton.Style st, Runnable r) {
        return addRenderableWidget(new FlatButton(x, y, w, h, label, st, b -> r.run()));
    }

    @Override
    protected void init() {
        pw = 250;
        ph = info.hereName.isEmpty() ? 182 : 232;
        left = (width - pw) / 2;
        top = (height - ph) / 2;
        texts.clear();
        int x = left + 80, w = pw - 92, y = top + 30;

        text(x, y, "§7ชื่อสนาม §8(เว้นว่าง = อัตโนมัติ)");
        EditBox box = new EditBox(font, x, y + 11, w, 16, Component.literal("name"));
        box.setMaxLength(16);
        box.setValue(name);
        box.setResponder(v -> name = v);
        addRenderableWidget(box);
        y += 34;
        y = stepper(x, y, w, "รัศมี", radius, 2, 128, v -> radius = v);
        y = stepper(x, y, w, "ความสูง", height, 3, 256, v -> height = v);
        text(x, y + 2, "§8ขนาดสนาม " + (radius * 2 + 1) + " × " + (radius * 2 + 1) + " บล็อก");
        y += 16;
        btn(x, y, w, 18, "บันทึก (ใช้ตอนโยน)", FlatButton.Style.PRIMARY, () -> {
            send("core_save", name, radius, height);
            onClose();
        });
        y += 26;

        if (!info.hereName.isEmpty()) {
            text(left + 12, y, "§l§b✦ คุณยืนอยู่ในสนาม §f" + info.hereName);
            y += 13;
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
        int r = left + pw, b = top + ph;
        g.fill(left - 3, top - 3, r + 3, b + 3, 0xFF07111F);
        g.fill(left - 1, top - 1, r + 1, b + 1, 0xFF2A6FB0);
        g.fillGradient(left, top, r, b, 0xFF0F2747, 0xFF071426);
        g.drawString(font, "§l⬡ ARENA CORE", left + 12, top + 10, 0xFFFFFFFF, false);
        g.fill(left + 10, top + 22, r - 10, top + 23, 0x664FC3F7);

        // โมเดล Core หมุนโชว์ด้านซ้าย
        float t = (minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0) + pt;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(left + 40, top + 92, 100);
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
