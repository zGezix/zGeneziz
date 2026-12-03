package com.example.isekaistatus.client;

import com.example.isekaistatus.hologram.HologramBlockEntity;
import com.example.isekaistatus.hologram.HologramOpenS2CPacket;
import com.example.isekaistatus.hologram.HologramSaveC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** หน้าตั้งค่าเครื่องฉายโฮโลแกรม (OP) */
public class HologramScreen extends Screen {
    /** เรียกจาก packet — แยกไว้ในคลาสฝั่ง client เพื่อไม่ให้เซิร์ฟโหลดคลาส Screen */
    public static void open(com.example.isekaistatus.hologram.HologramOpenS2CPacket pkt) {
        net.minecraft.client.Minecraft.getInstance().setScreen(new HologramScreen(pkt));
    }

    private static final int ICE = 0xFFB8ECFF;
    private static final String[] MODES = {"หันทิศคงที่", "หมุนรอบตัว", "หันหาคนดู"};
    private final HologramOpenS2CPacket d;
    private String name;
    private float radius, scale, yaw, lift;
    private int mode;
    private boolean showName;
    private int pw, ph, left, top;
    private final List<Object[]> texts = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();

    public HologramScreen(HologramOpenS2CPacket d) {
        super(Component.literal("Hologram"));
        this.d = d;
        name = d.name; radius = d.radius; scale = d.scale; yaw = d.yaw; lift = d.height; mode = d.mode; showName = d.showName;
    }

    private void text(int x, int y, String s) { texts.add(new Object[]{x, y, s}); }

    private void btn(int x, int y, int w, int h, String label, FlatButton.Style st, Runnable r) {
        addRenderableWidget(new FlatButton(x, y, w, h, label, st, b -> r.run()));
    }

    private int stepper(int x, int y, int w, String label, String value, Runnable minus, Runnable plus) {
        text(x, y + 4, "§7" + label);
        btn(x + 60, y, 18, 16, "−", FlatButton.Style.NORMAL, () -> { minus.run(); rebuildWidgets(); });
        text(x + 60 + 20 + (w - 60 - 40) / 2 - font.width(value) / 2, y + 4, "§f§l" + value);
        btn(x + w - 18, y, 18, 16, "+", FlatButton.Style.NORMAL, () -> { plus.run(); rebuildWidgets(); });
        return y + 20;
    }

    @Override
    protected void init() {
        pw = 250;
        int row = height < 230 ? 18 : 20;
        ph = 30 + 30 + row * 5 + 22 + 30;
        left = (width - pw) / 2;
        top = Math.max(2, (height - ph) / 2);
        texts.clear();
        int x = left + 12, w = pw - 24, y = top + 30;
        EditBox box = new EditBox(font, x, y, w, 16, Component.literal("name"));
        box.setMaxLength(16);
        box.setValue(name);
        box.setHint(Component.literal("ชื่อผู้เล่น (Minecraft) เช่น Notch"));
        box.setResponder(v -> name = v);
        addRenderableWidget(box);
        y += 22;
        text(x, y, "§8ใช้สกินและ avatar Figura ของผู้เล่นคนนี้");
        y += 10;
        y = stepper(x, y, w, "โผล่เมื่อใกล้", String.format("%.0f บล็อก", radius), () -> radius = Math.max(1, radius - 1), () -> radius = Math.min(48, radius + 1)) - 20 + row;
        y = stepper(x, y, w, "ขนาด", String.format("%.2fx", scale), () -> scale = Math.max(0.25f, scale - 0.25f), () -> scale = Math.min(6, scale + 0.25f)) - 20 + row;
        y = stepper(x, y, w, "ความสูงลอย", String.format("%.1f", lift), () -> lift = Math.max(-2, lift - 0.5f), () -> lift = Math.min(12, lift + 0.5f)) - 20 + row;
        text(x, y + 4, "§7การหัน");
        btn(x + 60, y, w - 60, 16, MODES[mode], FlatButton.Style.GHOST, () -> { mode = (mode + 1) % 3; rebuildWidgets(); });
        y += row;
        if (mode == HologramBlockEntity.MODE_FIXED)
            y = stepper(x, y, w, "ทิศ", String.format("%.0f°", ((yaw % 360) + 360) % 360), () -> yaw -= 15, () -> yaw += 15) - 20 + row;
        else y += row;
        btn(x, y, w, 16, showName ? "แสดงชื่อ: เปิด" : "แสดงชื่อ: ปิด", showName ? FlatButton.Style.NORMAL : FlatButton.Style.GHOST, () -> { showName = !showName; rebuildWidgets(); });
        y += 22;
        btn(x, y, w, 18, "บันทึก", FlatButton.Style.PRIMARY, () -> {
            ModMessages.sendToServer(new HologramSaveC2SPacket(new HologramOpenS2CPacket(d.pos, name, radius, scale, yaw, lift, mode, showName)));
            onClose();
        });
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        UiTheme.panel(g, font, left, top, pw, ph, "✦ HOLOGRAM", openedAt);
        super.render(g, mx, my, pt);
        for (Object[] tx : texts) g.drawString(font, (String) tx[2], (int) tx[0], (int) tx[1], ICE, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
