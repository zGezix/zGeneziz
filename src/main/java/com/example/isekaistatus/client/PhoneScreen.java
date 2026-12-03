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

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * โทรศัพท์ต่างโลก (โฉมใหม่) — เหลือแอปเดียว: จัดการสนามประลอง
 * ธีมฟ้า-น้ำเงิน ปุ่มแบน แบ่งเป็นการ์ด: สร้างรอบตัว / เลือกมุมเอง / รายชื่อสนาม
 */
public class PhoneScreen extends Screen {
    private static final int SKY = 0xFF4FC3F7, ICE = 0xFFB8ECFF, MUTED = 0xFF7F9BB8;

    private PhoneDataS2CPacket data;
    private String arenaName;
    private int radius = 15, height = 16, scroll = 0;
    private int pw, ph, left, top;
    private final List<Object[]> texts = new ArrayList<>();     // x, y, text, color
    private final List<int[]> cards = new ArrayList<>();        // x, y, w, h

    public PhoneScreen(PhoneDataS2CPacket data) {
        super(Component.literal("Arena Phone"));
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

    private void text(int x, int y, String s, int color) {
        texts.add(new Object[]{x, y, s, color});
    }

    private FlatButton btn(int x, int y, int w, int h, String label, FlatButton.Style st, Runnable r) {
        return addRenderableWidget(new FlatButton(x, y, w, h, label, st, b -> r.run()));
    }

    @Override
    protected void init() {
        pw = 196;
        ph = Math.min(330, height - 10);
        left = (width - pw) / 2;
        top = (height - ph) / 2;
        texts.clear();
        cards.clear();

        int x = left + 12, w = pw - 24, y = top + 40;

        if (!data.op) {
            text(x, y + 40, "§cเฉพาะผู้ดูแล (OP) เท่านั้น", 0xFFFFFFFF);
            text(x, y + 54, "§7ขอสิทธิ์จากแอดมินเซิร์ฟเวอร์", 0xFFFFFFFF);
            return;
        }

        // ---- การ์ด 1: สร้างรอบตัว ----
        cards.add(new int[]{x - 4, y - 4, w + 8, 104});
        text(x, y, "§l✦ สร้างสนามรอบตัวฉัน", ICE);
        EditBox name = new EditBox(font, x, y + 12, w, 16, Component.literal("name"));
        name.setMaxLength(16);
        name.setValue(arenaName);
        name.setResponder(v -> arenaName = v);
        name.setTextColor(0xFFFFFF);
        addRenderableWidget(name);
        y += 32;
        y = stepper(x, y, w, "รัศมี", radius, 5, 2, 128, v -> radius = v);
        y = stepper(x, y, w, "ความสูง", height, 4, 2, 256, v -> height = v);
        btn(x, y, w, 18, "⚔  สร้างสนาม", FlatButton.Style.PRIMARY, () -> send("arena_here", arenaName, radius, height));
        y += 30;

        // ---- การ์ด 2: เลือกมุมเอง ----
        BlockPos c1 = data.corner1, c2 = data.corner2;
        cards.add(new int[]{x - 4, y - 4, w + 8, 62});
        text(x, y, "§l✦ เลือกมุมเอง", ICE);
        text(x, y + 12, "§b● มุม 1  §f" + (c1 == null ? "§8ยังไม่เลือก" : c1.getX() + ", " + c1.getY() + ", " + c1.getZ()), 0xFFFFFFFF);
        text(x, y + 22, "§b● มุม 2  §f" + (c2 == null ? "§8ยังไม่เลือก" : c2.getX() + ", " + c2.getY() + ", " + c2.getZ()), 0xFFFFFFFF);
        FlatButton make = btn(x, y + 36, w - 44, 16, "สร้างจากมุม", FlatButton.Style.NORMAL, () -> send("arena_corners", arenaName, 0, 0));
        make.active = c1 != null && c2 != null;
        btn(x + w - 40, y + 36, 40, 16, "ล้าง", FlatButton.Style.GHOST, () -> send("corners_clear", "", 0, 0)).active = c1 != null;
        if (c1 == null) text(x + 84, y, "§8(คลิกขวาบล็อก)", 0xFFFFFFFF);
        y += 68;

        // ---- การ์ด 3: รายชื่อสนาม ----
        int listTop = y;
        int listH = top + ph - 22 - listTop;
        cards.add(new int[]{x - 4, y - 4, w + 8, listH + 4});
        text(x, y, "§l✦ สนามทั้งหมด §r§7(" + data.arenas.size() + ")", ICE);
        y += 13;
        int rows = Math.max(1, (listH - 16) / 22);
        scroll = Mth.clamp(scroll, 0, Math.max(0, data.arenas.size() - rows));
        if (data.arenas.size() > rows) {
            btn(x + w - 34, listTop - 2, 16, 11, "▲", FlatButton.Style.GHOST, () -> { scroll--; rebuildWidgets(); }).active = scroll > 0;
            btn(x + w - 16, listTop - 2, 16, 11, "▼", FlatButton.Style.GHOST, () -> { scroll++; rebuildWidgets(); }).active = scroll < data.arenas.size() - rows;
        }
        if (data.arenas.isEmpty()) text(x, y + 4, "§8ยังไม่มีสนาม — สร้างด้านบนได้เลย", 0xFFFFFFFF);
        for (int i = 0; i < rows && scroll + i < data.arenas.size(); i++) {
            String[] a = data.arenas.get(scroll + i);
            int ry = y + i * 22;
            text(x + 2, ry + 2, "§f" + a[0], 0xFFFFFFFF);
            text(x + 2, ry + 11, "§8" + font.plainSubstrByWidth(a[1], w - 72), 0xFFFFFFFF);
            btn(x + w - 66, ry + 2, 32, 16, "ไป", FlatButton.Style.NORMAL, () -> send("arena_tp", a[0], 0, 0));
            btn(x + w - 32, ry + 2, 32, 16, "ลบ", FlatButton.Style.DANGER, () -> send("arena_remove", a[0], 0, 0));
        }
    }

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
        int r = left + pw, b = top + ph;

        // ตัวเครื่อง: กรอบนอกมุมตัด + เงาเรือง
        g.fill(left - 6, top - 3, r + 6, b + 3, 0xFF07111F);
        g.fill(left - 3, top - 6, r + 3, b + 6, 0xFF07111F);
        g.fill(left - 2, top - 2, r + 2, b + 2, 0xFF2A6FB0);
        g.fillGradient(left, top, r, b, 0xFF0F2747, 0xFF071426);
        // เส้นสแกนบางๆ (วาดน้อยชิ้น ไม่หนักเครื่อง)
        for (int yy = top + 36; yy < b - 10; yy += 6) g.fill(left + 2, yy, r - 2, yy + 1, 0x084FC3F7);
        // แถบบน: เวลา + ไอคอนสัญญาณ/แบต
        g.fill(left + pw / 2 - 22, top - 2, left + pw / 2 + 22, top + 3, 0xFF07111F);
        g.drawString(font, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), left + 8, top + 6, ICE, false);
        for (int i = 0; i < 4; i++) g.fill(r - 40 + i * 4, top + 13 - i * 2 - 2, r - 38 + i * 4, top + 13, SKY);
        g.fill(r - 20, top + 6, r - 8, top + 13, 0xFF000000);
        g.renderOutline(r - 21, top + 5, 14, 9, ICE);
        g.fill(r - 19, top + 7, r - 10, top + 12, 0xFF7CFC8A);
        // หัวข้อ
        g.drawCenteredString(font, "§l⚔ ARENA", left + pw / 2, top + 21, 0xFFFFFFFF);
        g.fill(left + 10, top + 32, r - 10, top + 33, 0x664FC3F7);

        // การ์ด
        for (int[] c : cards) {
            g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], 0x66132C4D);
            g.renderOutline(c[0], c[1], c[2], c[3], 0x553D7DB8);
            g.fill(c[0], c[1], c[0] + 2, c[1] + c[3], SKY);
        }

        super.render(g, mouseX, mouseY, pt);
        for (Object[] t : texts) g.drawString(font, (String) t[2], (int) t[0], (int) t[1], (int) t[3], false);

        // แถบโฮม
        g.fill(left + pw / 2 - 26, b - 8, left + pw / 2 + 26, b - 5, 0xAAB8ECFF);
        g.drawCenteredString(font, "§8คลิกขวาบล็อกด้วยโทรศัพท์ = เลือกมุม", left + pw / 2, b - 18, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
