package com.example.isekaistatus.client;

import com.example.isekaistatus.network.CrystalInfoS2CPacket;
import com.example.isekaistatus.network.CrystalTeamC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.spawn.CrystalType;
import com.example.isekaistatus.spawn.SpawnCrystalData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** หน้าจอคลิกขวาคริสตัล: OP เลือกทีมได้ (สูงสุด 5), คนอื่นดูได้อย่างเดียว */
public class SpawnCrystalScreen extends Screen {
    private static final int PER_PAGE = 10, PANEL_W = 260, PANEL_H = 214;

    private CrystalInfoS2CPacket info;
    private final long openedAt = System.currentTimeMillis();
    private int page = 0;

    public SpawnCrystalScreen(CrystalInfoS2CPacket info) {
        super(Component.literal("Spawn Crystal"));
        this.info = info;
    }

    public BlockPos getPos() {
        return info.pos;
    }

    public void update(CrystalInfoS2CPacket newInfo) {
        this.info = newInfo;
        rebuildWidgets();
    }

    /** ทีมทั้งหมด + ทีมที่ผูกไว้แต่ถูกลบออกจากเซิร์ฟแล้ว (ให้ OP เอาออกได้) */
    private List<String> teamList() {
        Set<String> set = new LinkedHashSet<>(info.allTeams);
        set.addAll(info.assignedTeams);
        return new ArrayList<>(set);
    }

    @Override
    protected void init() {
        int left = (width - PANEL_W) / 2, top = (height - PANEL_H) / 2;
        List<String> teams = teamList();
        int pages = Math.max(1, (teams.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= teams.size()) break;
            String team = teams.get(idx);
            boolean assigned = info.assignedTeams.contains(team);
            boolean missing = !info.allTeams.contains(team);
            String label = (assigned ? "§a✔ " : "§8□ ") + "§f" + team + (missing ? " §c(ทีมถูกลบแล้ว)" : "");
            int col = i % 2, row = i / 2;
            FlatButton btn = new FlatButton(left + 12 + col * 120, top + 64 + row * 24, 116, 20, label,
                    assigned ? FlatButton.Style.PRIMARY : FlatButton.Style.NORMAL,
                    b -> ModMessages.sendToServer(new CrystalTeamC2SPacket(info.pos, team, !assigned)));
            boolean full = !assigned && info.assignedTeams.size() >= SpawnCrystalData.MAX_TEAMS;
            btn.active = info.canEdit && !full && !(missing && !assigned);
            addRenderableWidget(btn);
        }

        if (pages > 1) {
            addRenderableWidget(new FlatButton(left + 12, top + PANEL_H - 30, 20, 20, "<", FlatButton.Style.GHOST,
                    b -> { page = Math.max(0, page - 1); rebuildWidgets(); })).active = page > 0;
            addRenderableWidget(new FlatButton(left + 36, top + PANEL_H - 30, 20, 20, ">", FlatButton.Style.GHOST,
                    b -> { page++; rebuildWidgets(); })).active = page < pages - 1;
        }
        addRenderableWidget(new FlatButton(left + PANEL_W - 72, top + PANEL_H - 30, 60, 20, "ปิด", FlatButton.Style.NORMAL, b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int left = (width - PANEL_W) / 2, top = (height - PANEL_H) / 2;
        CrystalType type = CrystalType.byId(info.crystalType);
        int accent = 0xFF000000 | type.color;

        UiTheme.panel(g, font, left, top, PANEL_W, PANEL_H, "✦ จุดเกิด: " + type.displayName, openedAt);
        g.fill(left + 8, top + 27, left + PANEL_W - 8, top + 28, accent);

        String assigned = info.assignedTeams.isEmpty() ? "§7(ยังไม่มีทีม)" : "§e" + String.join("§7, §e", info.assignedTeams);
        g.drawString(font, "ทีมที่เกิดที่นี่ (" + info.assignedTeams.size() + "/" + SpawnCrystalData.MAX_TEAMS + "): ", left + 12, top + 32, 0xBFD4E6, false);
        g.drawString(font, font.plainSubstrByWidth(assigned, PANEL_W - 24), left + 12, top + 44, 0xFFFFFF, false);

        if (!info.canEdit) {
            g.drawCenteredString(font, "§7เฉพาะ OP เท่านั้นที่เปลี่ยนทีมได้", left + PANEL_W / 2, top + PANEL_H - 44, 0xFFFFFF);
        } else if (info.allTeams.isEmpty()) {
            g.drawCenteredString(font, "§7ยังไม่มีทีมในเซิร์ฟ — สร้างด้วย /team add <ชื่อ>", left + PANEL_W / 2, top + 100, 0xFFFFFF);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
