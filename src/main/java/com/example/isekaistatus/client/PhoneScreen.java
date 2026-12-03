package com.example.isekaistatus.client;

import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.network.PhoneActionC2SPacket;
import com.example.isekaistatus.network.PhoneDataS2CPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * หน้าจัดการสนามประลอง (เปิดด้วยคริสตัลสนาม) — อยู่กลางจอ 2 คอลัมน์
 *  ซ้าย: สร้างสนามรอบตัว + เลือกมุมเอง   ขวา: รายชื่อสนามทั้งหมด (ไป / ลบ)
 */
public class PhoneScreen extends Screen {
    private PhoneDataS2CPacket data;
    private String arenaName;
    private int radius = 15, height = 16, scroll = 0, presetIdx = 0;
    private int pw, ph, left, top;
    private final long openedAt = System.currentTimeMillis();
    private final List<Object[]> texts = new ArrayList<>();

    public PhoneScreen(PhoneDataS2CPacket data) {
        super(Component.literal("Arena Crystal"));
        this.data = data;
        this.arenaName = "arena" + (data.arenas.size() + 1);
    }

    public void update(PhoneDataS2CPacket d) {
        this.data = d;
        rebuildWidgets();
    }

    private void send(String action, String a, int n1, int n2) {
        ModMessages.sendToServer(new PhoneActionC2SPacket(action, a, "", n1, n2));
    }

    private void sendB(String action, String a, String b, int n1, int n2) {
        ModMessages.sendToServer(new PhoneActionC2SPacket(action, a, b, n1, n2));
    }

    private String presetId() {
        return presetIdx <= 0 || presetIdx > data.presets.size() ? "none" : data.presets.get(presetIdx - 1)[0];
    }

    private String presetName() {
        return presetIdx <= 0 || presetIdx > data.presets.size() ? "ไม่มี" : data.presets.get(presetIdx - 1)[1];
    }

    private void text(int x, int y, String s, int color) {
        texts.add(new Object[]{x, y, s, color});
    }

    private FlatButton btn(int x, int y, int w, int h, String label, FlatButton.Style st, Runnable r) {
        return addRenderableWidget(new FlatButton(x, y, w, h, label, st, b -> r.run()));
    }

    @Override
    protected void init() {
        pw = Math.min(380, width - 20);
        ph = Math.min(262, height - 6);
        left = (width - pw) / 2;
        top = Math.max(2, (height - ph) / 2);
        boolean compact = ph < 262;
        texts.clear();

        if (!data.op) {
            text(left + 20, top + 50, "§cเฉพาะผู้ดูแล (OP) เท่านั้น", 0xFFFFFFFF);
            text(left + 20, top + 64, "§7ขอสิทธิ์จากแอดมินเซิร์ฟเวอร์", 0xFFFFFFFF);
            return;
        }

        int colW = (pw - 42) / 2;
        int lx = left + 14, rx = left + 28 + colW, y = top + 36;

        // ===== คอลัมน์ซ้าย: สร้าง =====
        EditBox name = new EditBox(font, lx, y + 12, colW, 16, Component.literal("name"));
        name.setMaxLength(16);
        name.setValue(arenaName);
        name.setResponder(v -> arenaName = v);
        addRenderableWidget(name);
        y += compact ? 30 : 34;
        y = stepper(lx, y, colW, "รัศมี", radius, 5, 2, 128, v -> radius = v);
        y = stepper(lx, y, colW, "ความสูง", height, 4, 2, 256, v -> height = v);
        // สิ่งปลูกสร้าง
        text(lx, y + 4, "§7สิ่งปลูกสร้าง", 0xFFFFFFFF);
        int total = data.presets.size() + 1;
        btn(lx + colW - 92, y, 18, 16, "‹", FlatButton.Style.NORMAL, () -> { presetIdx = (presetIdx + total - 1) % total; rebuildWidgets(); });
        String pn = font.plainSubstrByWidth(presetName(), 52);
        text(lx + colW - 46 - font.width(pn) / 2, y + 4, (presetIdx == 0 ? "§8" : "§b") + pn, 0xFFFFFFFF);
        btn(lx + colW - 18, y, 18, 16, "›", FlatButton.Style.NORMAL, () -> { presetIdx = (presetIdx + 1) % total; rebuildWidgets(); });
        y += compact ? 18 : 20;
        btn(lx, y + 2, colW, 18, "⚔  สร้างสนามรอบตัวฉัน", FlatButton.Style.PRIMARY, () -> sendB("arena_here", arenaName, presetId(), radius, height));
        y += compact ? 24 : 30;

        BlockPos c1 = data.corner1, c2 = data.corner2;
        text(lx, y + 12, "§b● §7มุม 1  §f" + (c1 == null ? "§8-" : c1.getX() + ", " + c1.getY() + ", " + c1.getZ()), 0xFFFFFFFF);
        text(lx, y + 22, "§b● §7มุม 2  §f" + (c2 == null ? "§8-" : c2.getX() + ", " + c2.getY() + ", " + c2.getZ()), 0xFFFFFFFF);
        FlatButton make = btn(lx, y + 34, colW - 40, 16, "สร้างจากมุม", FlatButton.Style.NORMAL, () -> sendB("arena_corners", arenaName, presetId(), 0, 0));
        make.active = c1 != null && c2 != null;
        btn(lx + colW - 36, y + 34, 36, 16, "ล้าง", FlatButton.Style.GHOST, () -> send("corners_clear", "", 0, 0)).active = c1 != null;
        cornerY = y;

        // ===== คอลัมน์ขวา: รายชื่อสนาม =====
        int listTop = top + 48, rowH = 26;
        int rows = Math.max(1, (top + ph - 30 - listTop) / rowH);
        scroll = Mth.clamp(scroll, 0, Math.max(0, data.arenas.size() - rows));
        if (data.arenas.size() > rows) {
            btn(rx + colW - 34, top + 34, 16, 11, "▲", FlatButton.Style.GHOST, () -> { scroll--; rebuildWidgets(); }).active = scroll > 0;
            btn(rx + colW - 16, top + 34, 16, 11, "▼", FlatButton.Style.GHOST, () -> { scroll++; rebuildWidgets(); }).active = scroll < data.arenas.size() - rows;
        }
        for (int i = 0; i < rows && scroll + i < data.arenas.size(); i++) {
            String[] a = data.arenas.get(scroll + i);
            int ry = listTop + i * rowH;
            text(rx + 6, ry + 4, "§f§l" + a[0], 0xFFFFFFFF);
            String st = a.length > 2 && !a[2].equals("ไม่มี") ? "§b🏛 " + a[2] : "§8" + a[1];
            text(rx + 6, ry + 14, font.plainSubstrByWidth(st, colW - 104), 0xFFFFFFFF);
            btn(rx + colW - 99, ry + 5, 30, 16, "ไป", FlatButton.Style.NORMAL, () -> send("arena_tp", a[0], 0, 0));
            btn(rx + colW - 66, ry + 5, 30, 16, presetIdx == 0 ? "ล้าง" : "เสก", FlatButton.Style.GHOST, () -> sendB("arena_structure", a[0], presetId(), 0, 0));
            btn(rx + colW - 33, ry + 5, 30, 16, "ลบ", FlatButton.Style.DANGER, () -> send("arena_remove", a[0], 0, 0));
        }
        listRows = Math.min(rows, data.arenas.size() - scroll);
        colWidth = colW;
        rightX = rx;
        leftX = lx;
    }

    private int cornerY, listRows, colWidth, rightX, leftX;

    private int stepper(int x, int y, int w, String label, int value, int step, int min, int max, java.util.function.IntConsumer set) {
        text(x, y + 4, "§7" + label, 0xFFFFFFFF);
        btn(x + w - 92, y, 18, 16, "−", FlatButton.Style.NORMAL, () -> { set.accept(Math.max(min, value - step)); rebuildWidgets(); });
        String v = value + " บล็อก";
        text(x + w - 46 - font.width(v) / 2, y + 4, "§f" + v, 0xFFFFFFFF);
        btn(x + w - 18, y, 18, 16, "+", FlatButton.Style.NORMAL, () -> { set.accept(Math.min(max, value + step)); rebuildWidgets(); });
        return y + 20;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        UiTheme.panel(g, font, left, top, pw, ph, "◆ ARENA CRYSTAL", openedAt);
        if (data.op) {
            UiTheme.section(g, font, leftX, top + 36, colWidth, "สร้างสนามใหม่");
            UiTheme.section(g, font, leftX, cornerY, colWidth, "เลือกมุมเอง");
            UiTheme.section(g, font, rightX, top + 36, colWidth - 40, "สนามทั้งหมด (" + data.arenas.size() + ")");
            g.fill(rightX - 8, top + 34, rightX - 7, top + ph - 26, 0x443D7DB8);
            for (int i = 0; i < listRows; i++) UiTheme.card(g, rightX, top + 48 + i * 26, colWidth, 24);
            if (data.arenas.isEmpty()) g.drawString(font, "§8ยังไม่มีสนาม", rightX + 6, top + 54, 0xFFFFFFFF, false);
        }
        super.render(g, mouseX, mouseY, pt);
        for (Object[] t : texts) g.drawString(font, (String) t[2], (int) t[0], (int) t[1], (int) t[3], false);
        g.drawCenteredString(font, "§8เลือกสิ่งปลูกสร้างทางซ้าย แล้วกด \"เสก\" ที่สนาม  ·  วางไฟล์ Axiom (.nbt) ใน config/isekaistatus/arena_presets", width / 2, top + ph - 16, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
