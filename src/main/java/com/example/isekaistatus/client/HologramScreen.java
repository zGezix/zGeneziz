package com.example.isekaistatus.client;

import com.example.isekaistatus.hologram.HologramBlockEntity;
import com.example.isekaistatus.hologram.HologramOpenS2CPacket;
import com.example.isekaistatus.hologram.HologramSaveC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.example.isekaistatus.hologram.HoloAssetUploadC2SPacket;
import com.example.isekaistatus.hologram.HoloAssets;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
    private boolean hasSkin, hasFig, slim;
    private String status = "";
    private long statusAt;
    private boolean loadingFolder;
    private int pw, ph, left, top;
    private final List<Object[]> texts = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();

    public HologramScreen(HologramOpenS2CPacket d) {
        super(Component.literal("Hologram"));
        this.d = d;
        name = d.name; radius = d.radius; scale = d.scale; yaw = d.yaw; lift = d.height; mode = d.mode; showName = d.showName;
        hasSkin = d.hasSkin; hasFig = d.hasFig; slim = d.slim;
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
        ph = 30 + 30 + row * 5 + 22 + 30 + 12 + row * 2 + 12;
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
        text(x, y, "§8รูปลักษณ์: " + (hasSkin ? "§aสกิน✔ " : "§7สกินสด ") + (hasFig ? "§aFigura✔" : "§7Figuraสด")
                + (hasSkin || hasFig ? " §8(แช่แข็งไว้)" : ""));
        y += 11;
        int bw3 = (w - 8) / 3;
        btn(x, y, bw3, 16, "📸 ถ่ายตอนนี้", FlatButton.Style.NORMAL, () -> captureNamed(true));
        btn(x + bw3 + 4, y, bw3, 16, "ใช้ของฉัน", FlatButton.Style.NORMAL, this::captureSelf);
        btn(x + (bw3 + 4) * 2, y, w - (bw3 + 4) * 2, 16, "ล้าง", FlatButton.Style.DANGER, () -> {
            ModMessages.sendToServer(new HoloAssetUploadC2SPacket(d.pos, HoloAssets.KIND_CLEAR, false, 0, 1, new byte[0]));
            hasSkin = hasFig = false; rebuildWidgets();
        });
        y += row;
        btn(x, y, 90, 16, slim ? "แขน: เล็ก" : "แขน: ปกติ", FlatButton.Style.GHOST, () -> { slim = !slim; rebuildWidgets(); });
        text(x + 96, y + 4, "§8ลากสกิน .png (ถึง 1024x1024) / โฟลเดอร์ Figura มาวาง");
        y += row + 2;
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
            boolean changed = !name.trim().equals(d.name);
            ModMessages.sendToServer(new HologramSaveC2SPacket(new HologramOpenS2CPacket(d.pos, name, radius, scale, yaw, lift, mode, showName)));
            // ตั้งคนใหม่ / ยังไม่เคยแช่แข็ง → ถ่ายรูปลักษณ์ตอนนี้เก็บไว้เลย (ถ้าคนนั้นออนไลน์)
            if (changed || (!hasSkin && !hasFig)) captureNamed(false);
            onClose();
        });
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        UiTheme.panel(g, font, left, top, pw, ph, "✦ HOLOGRAM", openedAt);
        super.render(g, mx, my, pt);
        for (Object[] tx : texts) g.drawString(font, (String) tx[2], (int) tx[0], (int) tx[1], ICE, false);
        if (loadingFolder) {
            Object r = HoloFigura.pollFolderLoad();
            if (r instanceof CompoundTag nbt) { loadingFolder = false; uploadFig(nbt); }
            else if (r == null) { loadingFolder = false; status("§cโหลดโฟลเดอร์ Figura ไม่สำเร็จ"); }
        }
        if (!status.isEmpty() && System.currentTimeMillis() - statusAt < 4000)
            g.drawCenteredString(font, status, left + pw / 2, top + ph + 4, 0xFFFFFFFF);
    }

    // ================= รูปลักษณ์ =================
    private void status(String s) { status = s; statusAt = System.currentTimeMillis(); }

    private void captureSelf() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        capture(mc.player, mc.player.getGameProfile().getId(), true);
    }

    private void captureNamed(boolean loud) {
        Minecraft mc = Minecraft.getInstance();
        String n = name.trim();
        if (n.isEmpty() || mc.getConnection() == null) return;
        AbstractClientPlayer ent = null;
        if (mc.level != null) for (AbstractClientPlayer pl : mc.level.players()) if (pl.getGameProfile().getName().equalsIgnoreCase(n)) ent = pl;
        PlayerInfo info = mc.getConnection().getPlayerInfo(n);
        if (ent != null) { capture(ent, ent.getUUID(), loud); return; }
        if (info != null) {
            byte[] png = readTexture(info.getSkinLocation());
            if (png != null) uploadSkin(png, "slim".equals(info.getModelName()));
            CompoundTag fig = HoloFigura.capture(info.getProfile().getId());
            if (fig != null) uploadFig(fig);
            if (loud) status(png != null ? "§aถ่ายรูปลักษณ์ของ " + n + " แล้ว" : "§cอ่านสกินไม่ได้");
            return;
        }
        if (loud) status("§c" + n + " ไม่ได้ออนไลน์ — ลากไฟล์สกินมาวางแทนได้");
    }

    private void capture(AbstractClientPlayer pl, UUID id, boolean loud) {
        byte[] png = readTexture(pl.getSkinTextureLocation());
        if (png != null) uploadSkin(png, "slim".equals(pl.getModelName()));
        CompoundTag fig = HoloFigura.capture(id);
        if (fig != null) uploadFig(fig);
        if (loud) status(png == null ? "§cอ่านสกินไม่ได้" : "§aถ่ายรูปลักษณ์แล้ว" + (fig != null ? " (+Figura)" : ""));
    }

    /** อ่านพิกเซลของ texture จากการ์ดจอ → PNG */
    private static byte[] readTexture(ResourceLocation rl) {
        try {
            var tex = Minecraft.getInstance().getTextureManager().getTexture(rl);
            RenderSystem.bindTexture(tex.getId());
            int w = GlStateManager._getTexLevelParameter(3553, 0, 4096), h = GlStateManager._getTexLevelParameter(3553, 0, 4097);
            if (w <= 0 || h <= 0 || w > 1024 || h > 1024) return null;
            try (NativeImage img = new NativeImage(w, h, false)) {
                img.downloadTexture(0, false);
                return img.asByteArray();
            }
        } catch (Throwable t) { return null; }
    }

    private void uploadSkin(byte[] png, boolean isSlim) {
        send(HoloAssets.KIND_SKIN, isSlim, png);
        hasSkin = true; slim = isSlim;
    }

    private void uploadFig(CompoundTag nbt) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(nbt, out);
            byte[] b = out.toByteArray();
            if (b.length > HoloAssets.MAX_FIG) { status("§cavatar Figura ใหญ่เกิน 3MB"); return; }
            send(HoloAssets.KIND_FIGURA, false, b);
            hasFig = true;
            status("§aบันทึก avatar Figura แล้ว");
        } catch (Exception e) { status("§cบันทึก Figura ไม่สำเร็จ"); }
    }

    private void send(int kind, boolean isSlim, byte[] data) {
        int total = Math.max(1, (data.length + HoloAssets.CHUNK - 1) / HoloAssets.CHUNK);
        for (int i = 0; i < total; i++) {
            int from = i * HoloAssets.CHUNK, to = Math.min(data.length, from + HoloAssets.CHUNK);
            ModMessages.sendToServer(new HoloAssetUploadC2SPacket(d.pos, kind, isSlim, i, total, java.util.Arrays.copyOfRange(data, from, to)));
        }
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        for (Path p : paths) {
            String n = p.getFileName().toString().toLowerCase();
            try {
                if (Files.isDirectory(p)) {
                    if (!HoloFigura.available()) { status("§cไม่พบม็อด Figura"); continue; }
                    if (HoloFigura.startFolderLoad(p)) { loadingFolder = true; status("§7กำลังโหลด avatar Figura…"); }
                    else status("§cโหลดโฟลเดอร์ไม่ได้");
                } else if (n.endsWith(".png")) {
                    byte[] b = Files.readAllBytes(p);
                    try (NativeImage img = NativeImage.read(new ByteArrayInputStream(b))) {
                        int iw = img.getWidth(), ih = img.getHeight();
                        // สกิน HD: สี่เหลี่ยมจัตุรัส 64/128/256/512/1024 (UV ของโมเดลเป็นสัดส่วน จึงใช้ได้ทุกขนาด)
                        if (iw != ih || iw < 64 || iw > 1024 || Integer.bitCount(iw) != 1) {
                            status("§cสกินต้องเป็นจัตุรัส 64 / 128 / 256 / 512 / 1024 px"); continue;
                        }
                    }
                    if (b.length > HoloAssets.MAX_SKIN) { status("§cไฟล์สกินใหญ่เกิน 4MB"); continue; }
                    uploadSkin(b, slim);
                    status("§aใส่สกินจากไฟล์แล้ว (" + b.length / 1024 + " KB — ใหญ่ๆ อาจอัปโหลดสักครู่)");
                } else if (n.endsWith(".moon") || n.endsWith(".nbt")) {
                    uploadFig(NbtIo.readCompressed(Files.newInputStream(p)));
                } else status("§cรองรับเฉพาะ .png / โฟลเดอร์ Figura / .moon");
            } catch (Exception e) { status("§cอ่านไฟล์ไม่ได้: " + p.getFileName()); }
        }
        rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
