package com.example.isekaistatus.client;

import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.network.PhoneActionC2SPacket;
import com.example.isekaistatus.network.PhoneDataS2CPacket;
import com.example.isekaistatus.spawn.CrystalType;
import com.example.isekaistatus.spawn.ModBlocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** หน้าจอโทรศัพท์ต่างโลก — ใช้แทนการพิมพ์คำสั่ง */
public class PhoneScreen extends Screen {
    private enum Page { HOME, ARENA, TEAM, CRYSTAL, GROK }

    private record App(String label, ItemStack icon, Runnable action) {}

    private PhoneDataS2CPacket data;
    private Page page = Page.HOME;

    // ค่าที่ต้องจำไว้ข้ามการวาดใหม่
    private String arenaName = "";
    private int radius = 15, height = 16;
    private String teamName = "", grokText = "";
    private String selectedTeam = null;
    private int arenaScroll = 0, teamScroll = 0, playerScroll = 0;

    private int pw, ph, left, top;
    private final List<int[]> iconSpots = new ArrayList<>();      // x, y, appIndex
    private final List<Object[]> textLines = new ArrayList<>();   // x, y, text, color
    private final List<Object[]> itemSpots = new ArrayList<>();   // x, y, stack

    public PhoneScreen(PhoneDataS2CPacket data) {
        super(Component.literal("Isekai Phone"));
        this.data = data;
        this.arenaName = "arena" + (data.arenas.size() + 1);
    }

    public void update(PhoneDataS2CPacket d) {
        this.data = d;
        if (selectedTeam != null && d.teams.stream().noneMatch(t -> t.name().equals(selectedTeam))) selectedTeam = null;
        rebuildWidgets();
    }

    private void send(String action, String a, String b, int n1, int n2) {
        ModMessages.sendToServer(new PhoneActionC2SPacket(action, a, b, n1, n2));
    }

    private void go(Page p) {
        page = p;
        rebuildWidgets();
    }

    private List<App> apps() {
        List<App> list = new ArrayList<>();
        list.add(new App("สถานะ", new ItemStack(Items.BOOK), () -> { StatusOverlay.toggle(); onClose(); }));
        if (data.canGrok) list.add(new App("Grok", new ItemStack(Items.ECHO_SHARD), () -> go(Page.GROK)));
        if (data.op) {
            list.add(new App("สนามประลอง", new ItemStack(Items.IRON_SWORD), () -> go(Page.ARENA)));
            list.add(new App("ทีม", new ItemStack(Items.CYAN_BANNER), () -> go(Page.TEAM)));
            list.add(new App("คริสตัล", new ItemStack(ModBlocks.CRYSTAL_ITEMS.get(CrystalType.FANTASY).get()), () -> go(Page.CRYSTAL)));
        }
        return list;
    }

    @Override
    protected void init() {
        pw = 184;
        ph = Math.min(300, height - 12);
        left = (width - pw) / 2;
        top = (height - ph) / 2;
        iconSpots.clear();
        textLines.clear();
        itemSpots.clear();

        if (page != Page.HOME) {
            addRenderableWidget(Button.builder(Component.literal("‹ กลับ"), b -> go(Page.HOME)).bounds(left + 10, top + 22, 44, 14).build());
        }
        switch (page) {
            case HOME -> initHome();
            case ARENA -> initArena();
            case TEAM -> initTeam();
            case CRYSTAL -> initCrystal();
            case GROK -> initGrok();
        }
    }

    private int x0() { return left + 10; }
    private int cw() { return pw - 20; }
    private int bottom() { return top + ph - 18; }

    private void text(int x, int y, String s, int color) {
        textLines.add(new Object[]{x, y, s, color});
    }

    // ---------------- HOME ----------------
    private void initHome() {
        List<App> apps = apps();
        int cell = cw() / 3;
        for (int i = 0; i < apps.size(); i++) {
            App app = apps.get(i);
            int x = x0() + (i % 3) * cell + (cell - 36) / 2;
            int y = top + 44 + (i / 3) * 60;
            addRenderableWidget(Button.builder(Component.empty(), b -> app.action().run()).bounds(x, y, 36, 36).build());
            iconSpots.add(new int[]{x, y, i});
        }
        if (!data.op) text(x0(), bottom() - 22, "§7แอปผู้ดูแลใช้ได้เฉพาะ OP", 0xFFFFFF);
    }

    // ---------------- ARENA ----------------
    private void initArena() {
        int x = x0(), w = cw(), y = top + 42;
        text(x, y, "§7ชื่อสนาม", 0xFFFFFF);
        EditBox name = new EditBox(font, x, y + 10, w, 16, Component.literal("name"));
        name.setMaxLength(16);
        name.setValue(arenaName);
        name.setResponder(v -> arenaName = v);
        addRenderableWidget(name);
        y += 32;

        y = stepper(x, y, "รัศมี", radius, 5, 2, 128, v -> radius = v);
        y = stepper(x, y, "ความสูง", height, 4, 2, 256, v -> height = v);

        addRenderableWidget(Button.builder(Component.literal("⚔ สร้างสนามรอบตัวฉัน"),
                b -> send("arena_here", arenaName, "", radius, height)).bounds(x, y, w, 18).build());
        y += 24;

        BlockPos c1 = data.corner1, c2 = data.corner2;
        text(x, y, "§aมุม 1: §f" + (c1 == null ? "§8-" : c1.getX() + ", " + c1.getY() + ", " + c1.getZ()), 0xFFFFFF);
        text(x, y + 10, "§bมุม 2: §f" + (c2 == null ? "§8-" : c2.getX() + ", " + c2.getY() + ", " + c2.getZ()), 0xFFFFFF);
        if (c1 == null) text(x, y + 20, "§8ถือโทรศัพท์ คลิกขวาบล็อก 2 จุด", 0xFFFFFF);
        y += 32;
        Button fromCorners = Button.builder(Component.literal("สร้างจากมุม 1-2"),
                b -> send("arena_corners", arenaName, "", 0, 0)).bounds(x, y, w - 24, 16).build();
        fromCorners.active = c1 != null && c2 != null;
        addRenderableWidget(fromCorners);
        addRenderableWidget(Button.builder(Component.literal("✖"), b -> send("corners_clear", "", "", 0, 0))
                .bounds(x + w - 20, y, 20, 16).build()).active = c1 != null;
        y += 22;

        text(x, y, "§eสนามทั้งหมด (" + data.arenas.size() + ")", 0xFFFFFF);
        y += 12;
        int rows = Math.max(1, (bottom() - y) / 20);
        arenaScroll = Mth.clamp(arenaScroll, 0, Math.max(0, data.arenas.size() - rows));
        for (int i = 0; i < rows && arenaScroll + i < data.arenas.size(); i++) {
            String[] a = data.arenas.get(arenaScroll + i);
            int ry = y + i * 20;
            text(x + 2, ry + 1, "§6" + a[0], 0xFFFFFF);
            text(x + 2, ry + 10, "§8" + font.plainSubstrByWidth(a[1], w - 70), 0xFFFFFF);
            addRenderableWidget(Button.builder(Component.literal("ไป"), b -> send("arena_tp", a[0], "", 0, 0))
                    .bounds(x + w - 62, ry + 1, 28, 16).build());
            addRenderableWidget(Button.builder(Component.literal("§cลบ"), b -> send("arena_remove", a[0], "", 0, 0))
                    .bounds(x + w - 32, ry + 1, 28, 16).build());
        }
        scrollButtons(x + w - 14, y - 12, data.arenas.size() > rows, () -> { arenaScroll--; rebuildWidgets(); }, () -> { arenaScroll++; rebuildWidgets(); });
        if (data.arenas.isEmpty()) text(x + 2, y + 2, "§8ยังไม่มีสนาม", 0xFFFFFF);
    }

    private int stepper(int x, int y, String label, int value, int step, int min, int max, java.util.function.IntConsumer set) {
        text(x, y + 4, "§7" + label, 0xFFFFFF);
        addRenderableWidget(Button.builder(Component.literal("-"), b -> { set.accept(Math.max(min, value - step)); rebuildWidgets(); })
                .bounds(x + 60, y, 20, 16).build());
        text(x + 86, y + 4, "§f" + value + " บล็อก", 0xFFFFFF);
        addRenderableWidget(Button.builder(Component.literal("+"), b -> { set.accept(Math.min(max, value + step)); rebuildWidgets(); })
                .bounds(x + cw() - 20, y, 20, 16).build());
        return y + 20;
    }

    private void scrollButtons(int x, int y, boolean show, Runnable up, Runnable down) {
        if (!show) return;
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> up.run()).bounds(x - 16, y - 2, 14, 12).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> down.run()).bounds(x, y - 2, 14, 12).build());
    }

    // ---------------- TEAM ----------------
    private void initTeam() {
        int x = x0(), w = cw(), y = top + 42;
        text(x, y, "§7สร้างทีมใหม่", 0xFFFFFF);
        EditBox name = new EditBox(font, x, y + 10, w - 46, 16, Component.literal("team"));
        name.setMaxLength(16);
        name.setValue(teamName);
        name.setResponder(v -> teamName = v);
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.literal("สร้าง"), b -> {
            send("team_create", teamName, "", 0, 0);
            selectedTeam = teamName.trim();
            teamName = "";
        }).bounds(x + w - 42, y + 10, 42, 16).build());
        y += 32;

        text(x, y, "§eทีม (" + data.teams.size() + ") §8— กดเพื่อเลือก", 0xFFFFFF);
        y += 11;
        int teamRows = Math.min(4, Math.max(1, data.teams.size()));
        teamScroll = Mth.clamp(teamScroll, 0, Math.max(0, data.teams.size() - teamRows));
        for (int i = 0; i < teamRows && teamScroll + i < data.teams.size(); i++) {
            PhoneDataS2CPacket.TeamInfo t = data.teams.get(teamScroll + i);
            boolean sel = t.name().equals(selectedTeam);
            String label = (sel ? "§b● " : "§7○ ") + "§f" + t.name() + " §8(" + t.members().size() + ")";
            addRenderableWidget(Button.builder(Component.literal(label), b -> { selectedTeam = t.name(); rebuildWidgets(); })
                    .bounds(x, y + i * 18, w - (sel ? 34 : 0), 16).build());
            if (sel) {
                addRenderableWidget(Button.builder(Component.literal("§cลบ"), b -> send("team_remove", t.name(), "", 0, 0))
                        .bounds(x + w - 32, y + i * 18, 32, 16).build());
            }
        }
        scrollButtons(x + w - 14, y - 11, data.teams.size() > teamRows, () -> { teamScroll--; rebuildWidgets(); }, () -> { teamScroll++; rebuildWidgets(); });
        if (data.teams.isEmpty()) text(x + 2, y + 4, "§8ยังไม่มีทีม", 0xFFFFFF);
        y += teamRows * 18 + 6;

        PhoneDataS2CPacket.TeamInfo sel = data.teams.stream().filter(t -> t.name().equals(selectedTeam)).findFirst().orElse(null);
        text(x, y, sel == null ? "§7ผู้เล่นออนไลน์ §8(เลือกทีมก่อน)" : "§7กดชื่อเพื่อเพิ่ม/เอาออกจาก §b" + sel.name(), 0xFFFFFF);
        y += 11;
        int rows = Math.max(1, (bottom() - y) / 18);
        playerScroll = Mth.clamp(playerScroll, 0, Math.max(0, data.players.size() - rows));
        for (int i = 0; i < rows && playerScroll + i < data.players.size(); i++) {
            String name2 = data.players.get(playerScroll + i);
            boolean member = sel != null && sel.members().contains(name2);
            String other = "";
            for (PhoneDataS2CPacket.TeamInfo t : data.teams) {
                if (t.members().contains(name2) && (sel == null || !t.name().equals(sel.name()))) other = " §8[" + t.name() + "]";
            }
            Button btn = Button.builder(Component.literal((member ? "§a✔ " : "§8□ ") + "§f" + name2 + other),
                    b -> { if (sel != null) send("team_toggle", sel.name(), name2, 0, 0); }).bounds(x, y + i * 18, w, 16).build();
            btn.active = sel != null;
            addRenderableWidget(btn);
        }
        scrollButtons(x + w - 14, y - 11, data.players.size() > rows, () -> { playerScroll--; rebuildWidgets(); }, () -> { playerScroll++; rebuildWidgets(); });
    }

    // ---------------- CRYSTAL ----------------
    private void initCrystal() {
        int x = x0(), w = cw(), y = top + 44;
        for (CrystalType t : CrystalType.values()) {
            addRenderableWidget(Button.builder(Component.literal("      " + t.displayName), b -> send("crystal_give", t.id, "", 0, 0))
                    .bounds(x, y, w, 22).build());
            itemSpots.add(new Object[]{x + 4, y + 3, new ItemStack(ModBlocks.CRYSTAL_ITEMS.get(t).get())});
            y += 26;
        }
        y += 4;
        text(x, y, "§7กดเพื่อรับคริสตัล แล้ววางลงพื้น", 0xFFFFFF);
        text(x, y + 11, "§7คลิกขวาคริสตัลเพื่อเลือกทีมที่เกิด", 0xFFFFFF);
        text(x, y + 22, "§8ทุบออกได้เฉพาะโหมด creative", 0xFFFFFF);
    }

    // ---------------- GROK ----------------
    private void initGrok() {
        int x = x0(), w = cw(), y = top + 44;
        text(x, y, "§7พิมพ์ข้อความถึง Grok", 0xFFFFFF);
        EditBox box = new EditBox(font, x, y + 10, w, 18, Component.literal("grok"));
        box.setMaxLength(120);
        box.setValue(grokText);
        box.setResponder(v -> grokText = v);
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.literal("ส่งให้ Grok ➤"), b -> {
            if (!grokText.isBlank()) {
                send("grok", grokText, "", 0, 0);
                grokText = "";
                rebuildWidgets();
            }
        }).bounds(x, y + 32, w, 18).build());
        y += 60;
        text(x, y, "§eคำสั่งด่วน", 0xFFFFFF);
        y += 11;
        String[] quick = {"สเตตัส", "ขอกลางวัน", "ขอกลางคืน", "หยุดฝน", "ขอฝนตก", "สวัสดี Grok"};
        int half = (w - 4) / 2;
        for (int i = 0; i < quick.length; i++) {
            String q = quick[i];
            addRenderableWidget(Button.builder(Component.literal(q), b -> send("grok", q, "", 0, 0))
                    .bounds(x + (i % 2) * (half + 4), y + (i / 2) * 20, half, 18).build());
        }
        y += 64;
        text(x, y, "§8คำตอบจะขึ้นในแชท", 0xFFFFFF);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (page == Page.GROK && (key == 257 || key == 335) && !grokText.isBlank()) { // Enter
            send("grok", grokText, "", 0, 0);
            grokText = "";
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    // ---------------- render ----------------
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        // ตัวเครื่อง
        g.fill(left - 4, top - 4, left + pw + 4, top + ph + 4, 0xFF0D1018);
        g.renderOutline(left - 4, top - 4, pw + 8, ph + 8, 0xFF00E5FF);
        g.fillGradient(left, top, left + pw, top + ph, 0xFF1B2B4A, 0xFF0A1022);
        g.fill(left + pw / 2 - 20, top - 2, left + pw / 2 + 20, top + 2, 0xFF000000); // รอยบาก
        // แถบสถานะด้านบน
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        g.drawString(font, time, left + 8, top + 6, 0xFFE0F7FF, false);
        String title = switch (page) {
            case HOME -> "Isekai Phone";
            case ARENA -> "สนามประลอง";
            case TEAM -> "ทีม";
            case CRYSTAL -> "คริสตัลจุดเกิด";
            case GROK -> "Grok";
        };
        g.drawString(font, "§l" + title, left + pw - 8 - font.width("§l" + title), top + 6, 0xFF7FF6FF, false);
        g.fill(left + 6, top + 17, left + pw - 6, top + 18, 0x6600E5FF);

        super.render(g, mouseX, mouseY, pt);

        List<App> apps = page == Page.HOME ? apps() : List.of();
        for (int[] s : iconSpots) {
            App app = apps.get(s[2]);
            g.renderItem(app.icon(), s[0] + 10, s[1] + 10);
            g.drawCenteredString(font, app.label(), s[0] + 18, s[1] + 40, 0xFFFFFFFF);
        }
        for (Object[] it : itemSpots) g.renderItem((ItemStack) it[2], (int) it[0], (int) it[1]);
        for (Object[] t : textLines) g.drawString(font, (String) t[2], (int) t[0], (int) t[1], (int) t[3], false);

        // ปุ่มโฮมด้านล่าง
        g.fill(left + pw / 2 - 24, top + ph - 8, left + pw / 2 + 24, top + ph - 5, 0xAAFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        // แตะแถบโฮมด้านล่าง = กลับหน้าแรก
        if (page != Page.HOME && my >= top + ph - 12 && my <= top + ph && Math.abs(mx - (left + pw / 2.0)) < 30) {
            go(Page.HOME);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
