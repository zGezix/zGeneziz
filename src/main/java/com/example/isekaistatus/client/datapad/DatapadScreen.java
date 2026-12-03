package com.example.isekaistatus.client.datapad;

import com.example.isekaistatus.client.KeyBindings;
import com.example.isekaistatus.config.ClientSettings;
import com.example.isekaistatus.datapad.CallManager;
import com.example.isekaistatus.datapad.DatapadServer;
import com.example.isekaistatus.datapad.ImageUploadC2SPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static com.example.isekaistatus.client.datapad.Ui.*;

/** Datapad — Celestix OS: แท็บเล็ตกระจกใส + บล็อกปุ่มด้านขวา */
public class DatapadScreen extends Screen {
    public enum App { HOME, IG, COMPOSE, COMMENTS, STORY, PHONE, CHATS, CHAT, GROUP_NEW, CONTACTS, CONTACT_EDIT, SETTINGS, SCANNER, SCAN_CARD, ADMIN, ADMIN_EDIT }

    public static final String OS_VERSION = "Celestix OS 3.4";
    private static final int S_PRIMARY = 0, S_GOOD = 1, S_DANGER = 2, S_GHOST = 3, S_IG = 4;
    private static final int CTRL = 88;
    private static final String[] DAYS = {"จันทร์", "อังคาร", "พุธ", "พฤหัสบดี", "ศุกร์", "เสาร์", "อาทิตย์"};
    private static final String[] MONTHS = {"ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.", "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."};

    private record Hit(int x, int y, int w, int h, boolean clip, Runnable run) {}
    private final List<Hit> hits = new ArrayList<>();

    private App app = App.HOME;
    private int scroll, contentH;
    private boolean stickBottom;
    private final long openedAt = System.currentTimeMillis();
    private long appAt = System.currentTimeMillis();
    private int x0, y0, W, H, sx, sy, sw, sh, cx, cy, cw, ch, clipH;

    private int postId;
    private String convId, dmNum, dmTitle = "";
    private final List<CompoundTag> storyQueue = new ArrayList<>();
    private int storyIdx;
    private long storyStart;
    private BufferedImage composeImg;
    private ImageCache.Img composeTex;
    private boolean phoneRecent;
    private final Set<String> groupPick = new LinkedHashSet<>();
    private String editNum;
    private String flashMsg;
    private long flashAt;
    private EditBox input, input2;
    private int fieldX, fieldY, fieldW, field2Y;
    private int[] scrollbar;
    private long lastImgClick;
    private int lastImgId = -1;
    // Scanner
    @Nullable private CompoundTag scanCard, editCard;
    private boolean scanning;
    private final List<EditBox> profFields = new ArrayList<>();
    private final List<int[]> profRects = new ArrayList<>();
    private static final String[] PROF_LABEL = {"ชื่อ", "อายุ", "เพศ", "เผ่าพันธุ์", "มิติ", "โลก", "ส่วนสูง", "น้ำหนัก", "สไตล์การต่อสู้", "ประวัติคร่าวๆ"};

    public DatapadScreen(@Nullable App start) {
        super(Component.literal("Datapad"));
        if (start != null) app = start;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        W = Math.min(width - 16, 540);
        H = Math.min(height - 16, 300);
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        sx = x0 + 12; sy = y0 + 12; sw = W - CTRL - 22; sh = H - 24;
        buildWidgets(true);
        DatapadClient.op("sync");
    }

    private boolean hasHeader() { return app != App.HOME && app != App.STORY && !(app == App.PHONE && DatapadClient.callState != CallManager.IDLE); }

    private void layoutContent() {
        cx = sx + 8; cw = sw - 16;
        int top = sy + 15 + (hasHeader() ? 24 : 0);
        cy = top;
        ch = sy + sh - 6 - top;
        clipH = ch;
    }

    // ---------- เปลี่ยนหน้า ----------
    private void setApp(App a) {
        if (app == App.COMPOSE && a != App.COMPOSE) { ImageCache.clearPreview(); composeTex = null; composeImg = null; }
        app = a;
        scroll = 0;
        appAt = System.currentTimeMillis();
        stickBottom = a == App.CHAT;
        if (minecraft != null) buildWidgets(false);
    }

    private void back() {
        switch (app) {
            case COMPOSE, COMMENTS, STORY -> setApp(App.IG);
            case CHAT, GROUP_NEW -> setApp(App.CHATS);
            case CONTACT_EDIT -> setApp(App.CONTACTS);
            case SCAN_CARD -> setApp(App.SCANNER);
            case ADMIN_EDIT -> setApp(App.ADMIN);
            case HOME -> onClose();
            default -> setApp(App.HOME);
        }
    }

    private EditBox field(int x, int y, int w, int max, String hint, String keep) {
        EditBox e = new EditBox(font, x + 8, y + 5, w - 16, 10, Component.literal(hint));
        e.setBordered(false);
        e.setMaxLength(max);
        e.setHint(Component.literal(hint).withStyle(s -> s.withColor(0x5C7189)));
        e.setTextColor(TEXT);
        e.setValue(keep);
        addRenderableWidget(e);
        return e;
    }

    private void buildWidgets(boolean keep) {
        String k1 = keep && input != null ? input.getValue() : "", k2 = keep && input2 != null ? input2.getValue() : "";
        clearWidgets();
        input = input2 = null;
        layoutContent();
        switch (app) {
            case COMMENTS, CHAT -> {
                clipH = ch - 24;
                fieldX = cx; fieldY = cy + ch - 19; fieldW = cw - 26;
                input = field(fieldX, fieldY, fieldW, app == App.CHAT ? 300 : 200, app == App.CHAT ? "พิมพ์ข้อความ…" : "เขียนความคิดเห็น…", k1);
                setInitialFocus(input);
            }
            case COMPOSE -> {
                fieldX = cx; fieldY = cy + ch - 42; fieldW = cw;
                input = field(fieldX, fieldY, fieldW, 200, "เขียนแคปชัน…", k1);
            }
            case GROUP_NEW -> {
                clipH = ch - 24;
                fieldX = cx; fieldY = cy + 14; fieldW = cw;
                input = field(fieldX, fieldY, fieldW, 32, "ตั้งชื่อกลุ่ม", k1);
            }
            case CONTACT_EDIT -> {
                fieldW = Math.min(cw - 20, 240); fieldX = cx + (cw - fieldW) / 2;
                fieldY = cy + 52; field2Y = cy + 90;
                input = field(fieldX, fieldY, fieldW, 5, "เช่น 48213", editNum != null && k1.isEmpty() ? editNum : k1);
                input.setFilter(s -> s.matches("[0-9]*"));
                if (editNum != null) input.setEditable(false);
                String alias = k2;
                if (editNum != null && alias.isEmpty())
                    for (CompoundTag c : list("contacts")) if (c.getString("num").equals(editNum)) alias = c.getString("alias");
                input2 = field(fieldX, field2Y, fieldW, 32, "ชื่อที่จะเมม", alias);
                setInitialFocus(editNum == null ? input : input2);
            }
            case ADMIN -> {
                fieldW = Math.min(cw - 80, 200); fieldX = cx; fieldY = cy + 16;
                input = field(fieldX, fieldY, fieldW, 16, "ID Minecraft เช่น Steve", k1);
                input.setFilter(v -> v.matches("[A-Za-z0-9_]*"));
            }
            case ADMIN_EDIT -> {
                profFields.clear(); profRects.clear();
                String[] keys = com.example.isekaistatus.datapad.ScannerData.FIELDS;
                int[] max = com.example.isekaistatus.datapad.ScannerData.MAX_LEN;
                int colW = (cw - 6) / 2, rowH = 21, y = cy + 2;
                for (int i = 0; i < keys.length; i++) {
                    boolean wide = i >= 8;
                    int x = wide ? cx : cx + (i % 2) * (colW + 6);
                    int w = wide ? cw : colW;
                    int fy = wide ? y + 4 * rowH + (i - 8) * rowH : y + (i / 2) * rowH;
                    String initVal = editCard != null ? editCard.getString(keys[i]) : "";
                    EditBox e = field(x + 52, fy, w - 52, max[i], PROF_LABEL[i], initVal);
                    profFields.add(e);
                    profRects.add(new int[]{x + 52, fy, w - 52});
                }
            }
            default -> {}
        }
    }

    // ---------- จาก DatapadClient ----------
    void onState() {
        if (app == App.CHAT && convId == null && dmNum != null) {
            for (CompoundTag c : list("convs"))
                if (!c.getBoolean("g") && c.getString("num").equals(dmNum)) { convId = c.getString("id"); break; }
        }
        if (app == App.COMMENTS && post(postId) == null) setApp(App.IG);
    }

    void onCallChanged() {
        if (DatapadClient.callState == CallManager.INCOMING || DatapadClient.callState == CallManager.OUTGOING) setApp(App.PHONE);
        else if (app == App.PHONE && minecraft != null) buildWidgets(false);
    }

    void flash(String msg) { flashMsg = msg; flashAt = System.currentTimeMillis(); }

    public void openCompose(@Nullable BufferedImage img) {
        if (app == App.COMPOSE) ImageCache.clearPreview();
        app = App.COMPOSE;
        appAt = System.currentTimeMillis();
        composeImg = img;
        composeTex = img == null ? null : ImageCache.setPreview(img);
        if (minecraft != null) buildWidgets(true);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths.isEmpty()) return;
        try {
            openCompose(ImageUtil.fromFile(paths.get(0)));
        } catch (Exception e) {
            flash("เปิดรูปไม่ได้: " + e.getMessage());
        }
    }

    @Override
    public void removed() {
        ImageCache.clearPreview();
        super.removed();
    }

    // ---------- ข้อมูล ----------
    private static List<CompoundTag> list(String key) {
        ListTag l = DatapadClient.state.getList(key, Tag.TAG_COMPOUND);
        List<CompoundTag> out = new ArrayList<>(l.size());
        for (int i = 0; i < l.size(); i++) out.add(l.getCompound(i));
        return out;
    }

    @Nullable private static CompoundTag post(int id) {
        for (CompoundTag p : list("posts")) if (p.getInt("id") == id) return p;
        return null;
    }

    @Nullable private CompoundTag conv() {
        for (CompoundTag c : list("convs")) {
            if (convId != null && c.getString("id").equals(convId)) return c;
            if (convId == null && dmNum != null && !c.getBoolean("g") && c.getString("num").equals(dmNum)) return c;
        }
        return null;
    }

    private static boolean isContact(String num) {
        for (CompoundTag c : list("contacts")) if (c.getString("num").equals(num)) return true;
        return false;
    }

    public static String ago(long t) {
        long s = Math.max(0, (DatapadClient.now() - t) / 1000);
        if (s < 60) return "เมื่อกี้";
        if (s < 3600) return (s / 60) + " นาที";
        if (s < 86400) return (s / 3600) + " ชม.";
        return (s / 86400) + " วัน";
    }

    public static String duration(long ms) {
        long s = Math.max(0, ms / 1000);
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    private int accent() {
        return switch (app) {
            case IG, COMPOSE, COMMENTS, STORY -> PINK;
            case PHONE -> GREEN;
            case CHATS, CHAT, GROUP_NEW -> 0xFF4F8CFF;
            case CONTACTS, CONTACT_EDIT -> AMBER;
            case SETTINGS -> VIOLET;
            case SCANNER, SCAN_CARD -> 0xFF3DE0C8;
            case ADMIN, ADMIN_EDIT -> 0xFFFFB547;
            default -> CYAN;
        };
    }

    // ---------- วาด ----------
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        hits.clear();
        g.fillGradient(0, 0, width, height, 0x99000000, 0xBB000000);
        drawBody(g, mx, my);
        drawWallpaper(g);
        drawStatusBar(g, mx, my);
        if (hasHeader()) drawHeader(g, mx, my);

        g.enableScissor(cx - 2, cy, cx + cw + 2, cy + clipH);
        switch (app) {
            case HOME -> renderHome(g, mx, my);
            case IG -> renderIg(g, mx, my);
            case COMPOSE -> renderCompose(g, mx, my);
            case COMMENTS -> renderComments(g, mx, my);
            case STORY -> renderStory(g, mx, my);
            case PHONE -> renderPhone(g, mx, my);
            case CHATS -> renderChats(g, mx, my);
            case CHAT -> renderChat(g, mx, my);
            case GROUP_NEW -> renderGroupNew(g, mx, my);
            case CONTACTS -> renderContacts(g, mx, my);
            case CONTACT_EDIT -> renderContactEdit(g, mx, my);
            case SETTINGS -> renderSettings(g, mx, my);
            case SCANNER -> renderScanner(g, mx, my);
            case SCAN_CARD -> renderScanCard(g, mx, my);
            case ADMIN -> renderAdmin(g, mx, my);
            case ADMIN_EDIT -> renderAdminEdit(g, mx, my);
        }
        if (scrollbar != null) rrect(g, scrollbar[0], scrollbar[1], 2, scrollbar[2], 1, alpha(accent(), 0.6f));
        g.disableScissor();
        drawFooter(g, mx, my);

        if (input != null) fieldBg(g, fieldX, fieldY, fieldW, input.isFocused());
        if (input2 != null) fieldBg(g, fieldX, field2Y, fieldW, input2.isFocused());
        if (app == App.ADMIN_EDIT) for (int i = 0; i < profFields.size(); i++) { int[] r = profRects.get(i); fieldBg(g, r[0], r[1], r[2], profFields.get(i).isFocused()); }
        super.render(g, mx, my, pt);

        // แถบสายระหว่างอยู่หน้าอื่น
        if (DatapadClient.callState != CallManager.IDLE && app != App.PHONE) {
            String s = DatapadClient.callState == CallManager.ACTIVE ? DatapadClient.callName + "  " + duration(System.currentTimeMillis() - DatapadClient.callStart) : "สาย: " + DatapadClient.callName;
            int bw = font.width(s) + 26, bx = sx + sw / 2 - bw / 2, by = sy + 2;
            rrect(g, bx, by, bw, 11, 5, 0xFF1E8F55);
            circle(g, bx + 7, by + 5.5f, 2.5f, System.currentTimeMillis() / 400 % 2 == 0 ? 0xFFFFFFFF : 0x88FFFFFF);
            g.drawString(font, s, bx + 14, by + 2, TEXT, false);
            hits.add(new Hit(bx, by, bw, 11, false, () -> setApp(App.PHONE)));
        }
        drawFlash(g);
        drawBoot(g);
    }

    private void drawFlash(GuiGraphics g) {
        if (flashMsg == null) return;
        long age = System.currentTimeMillis() - flashAt;
        if (age > 3200) { flashMsg = null; return; }
        float a = age < 150 ? age / 150f : age > 2700 ? (3200 - age) / 500f : 1f;
        int w = font.width(flashMsg) + 24, fx = sx + sw / 2 - w / 2, fy = sy + sh - 28 + (int) ((1 - Math.min(1, age / 150f)) * 6);
        rrect(g, fx, fy, w, 16, 8, alpha(0xF0182638, a));
        rrect(g, fx, fy + 15, w, 1, 0, alpha(CYAN, a * 0.8f));
        g.drawCenteredString(font, flashMsg, fx + w / 2, fy + 4, alpha(TEXT, Math.max(0.05f, a)));
    }

    private void drawBoot(GuiGraphics g) {
        long age = System.currentTimeMillis() - openedAt;
        if (age > 900) return;
        float a = age < 500 ? 1f : 1f - (age - 500) / 400f;
        g.fill(sx, sy, sx + sw, sy + sh, alpha(0xFF050A12, a));
        int lw = (int) (Math.min(sw - 30, 160) * (0.85f + 0.15f * Math.min(1f, age / 400f))), lh = lw * 108 / 256;
        logo(g, sx + (sw - lw) / 2, sy + (sh - lh) / 2 - 6, lw, a);
    }

    private static final net.minecraft.resources.ResourceLocation LOGO =
            new net.minecraft.resources.ResourceLocation(com.example.isekaistatus.IsekaiStatusMod.MOD_ID, "textures/gui/celestix_logo.png");

    /** โลโก้ Celestix (256x108) */
    private static void logo(GuiGraphics g, int x, int y, int w, float a) {
        int h = w * 108 / 256;
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, Math.max(0f, Math.min(1f, a)));
        g.blit(LOGO, x, y, w, h, 0, 0, 256, 108, 256, 108);
        g.setColor(1f, 1f, 1f, 1f);
    }

    private void fieldBg(GuiGraphics g, int x, int y, int w, boolean focus) {
        rrect(g, x, y, w, 19, 9, focus ? 0xFF16273A : 0xFF111E2D);
        if (focus) {
            rrect(g, x + 8, y + 17, w - 16, 1, 0, accent());
        }
    }

    private void drawBody(GuiGraphics g, int mx, int my) {
        int gx1 = x0 + W - CTRL + 4;
        g.fill(x0 + 6, y0 + 8, x0 + W + 6, y0 + H + 8, 0x77000000);
        // กระจก
        g.fill(x0, y0 + 4, gx1, y0 + H - 4, 0xC00C151E);
        g.fillGradient(x0 + 2, y0, gx1, y0 + 6, 0xBBA6BBCF, 0x33405870);
        g.fillGradient(x0 + 2, y0 + H - 6, gx1, y0 + H, 0x33405870, 0xBBA6BBCF);
        g.fill(x0 + 2, y0, gx1, y0 + 1, 0xCCEAF6FF);
        g.fill(x0 + 2, y0 + H - 1, gx1, y0 + H, 0xCCEAF6FF);
        rrect(g, x0 - 3, y0 + 6, 6, H - 12, 2, 0xFF2A3038);
        for (int i = 0; i < H - 8; i += 2) {
            int off = (int) (i * 0.55f);
            int xa = x0 + 70 + off, xb = Math.min(gx1 - 2, xa + 50);
            if (xa < gx1 - 2) g.fill(xa, y0 + 4 + i, xb, y0 + 6 + i, 0x07FFFFFF);
        }
        // ขั้วต่อ
        for (int i = 0; i < 6; i++) g.fill(x0 + W / 2 - 40 + i * 5, y0 + H - 3, x0 + W / 2 - 37 + i * 5, y0 + H - 1, 0xFFD9A441);

        // บล็อกควบคุม
        int bx = x0 + W - CTRL;
        rgrad(g, bx, y0 + 1, CTRL, H - 2, 7, 0xFF2E353E, 0xFF1A1F25);
        rrect(g, bx + 6, y0 + 8, CTRL - 12, H - 16, 5, 0xFF161A1F);
        g.fill(bx + 10, y0 + 1, x0 + W - 10, y0 + 3, 0xFF4FC3F7);
        hwKey(g, bx + 12, y0 + 16, 28, 18, "Fn", mx, my, () -> setApp(App.HOME));
        hwKey(g, bx + 44, y0 + 16, 28, 18, "SET", mx, my, () -> setApp(App.SETTINGS));
        boolean alert = DatapadClient.callState != CallManager.IDLE || !DatapadClient.TOASTS.isEmpty();
        rrect(g, bx + 74, y0 + 16, 8, 18, 2, alert && System.currentTimeMillis() / 300 % 2 == 0 ? 0xFFB8ECFF : 0xFF2A7FA8);
        // D-pad
        int dcx = bx + CTRL / 2, dcy = y0 + H / 2 - 4, r = 24;
        for (int dy = -r; dy <= r; dy++) {
            int hw = r - Math.abs(dy);
            g.fill(dcx - hw, dcy + dy, dcx + hw + 1, dcy + dy + 1, Math.abs(dy) > r - 3 ? 0xFF3C4550 : 0xFF2A313A);
        }
        for (int dy = -r + 5; dy <= r - 5; dy++) {
            int hw = r - 5 - Math.abs(dy);
            g.fill(dcx - hw, dcy + dy, dcx + hw + 1, dcy + dy + 1, 0xFF1D2229);
        }
        g.fill(dcx - 12, dcy, dcx + 13, dcy + 1, 0xDDEAF6FF);
        g.fill(dcx, dcy - 12, dcx + 1, dcy + 13, 0xDDEAF6FF);
        boolean hovPad = Math.abs(mx - dcx) + Math.abs(my - dcy) <= r;
        if (hovPad) ring(g, dcx + 0.5f, dcy + 0.5f, 4, 1, CYAN);
        hits.add(new Hit(dcx - 8, dcy - r, 17, 14, false, () -> scrollBy(-40)));
        hits.add(new Hit(dcx - 8, dcy + r - 13, 17, 14, false, () -> scrollBy(40)));
        hits.add(new Hit(dcx - r, dcy - 8, 14, 17, false, this::back));
        hits.add(new Hit(dcx + r - 13, dcy - 8, 14, 17, false, () -> { if (app == App.STORY) nextStory(); }));
        // โลโก้ + ลำโพง
        circle(g, bx + 18, y0 + H - 52, 4, 0xFFFFD84D);
        circle(g, bx + 26, y0 + H - 54, 3.5f, 0xFF4FC3F7);
        circle(g, bx + 21, y0 + H - 45, 2.5f, 0xFFEAF6FF);
        for (int i = 0; i < 5; i++) for (int j = 0; j < 4; j++)
            circle(g, bx + 48 + i * 5, y0 + H - 56 + j * 5, 1.4f, 0xFF07090B);
        text(g, font, "CELESTIX", bx + 13, y0 + H - 30, 0xFFEAF6FF, 0.7f);
        text(g, font, "DATAPAD  D4", bx + 13, y0 + H - 22, 0xFF4FC3F7, 0.6f);
    }

    private void hwKey(GuiGraphics g, int x, int y, int w, int h, String label, int mx, int my, Runnable r) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        rgrad(g, x, y, w, h, 3, hov ? 0xFF46505C : 0xFF3A424C, hov ? 0xFF2A313A : 0xFF22282F);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, 0xFF0B0D10);
        textC(g, font, label, x + w / 2f, y + (h - 6) / 2f, 0xFFDDE6EE, 0.75f);
        hits.add(new Hit(x, y, w, h, false, r));
    }

    private void drawWallpaper(GuiGraphics g) {
        g.fillGradient(sx, sy, sx + sw, sy + sh, BG_TOP, BG_BOT);
        int acc = accent();
        float t = (System.currentTimeMillis() % 12000) / 12000f;
        // แสงฟุ้ง
        for (int i = 6; i > 0; i--) circle(g, sx + sw * (0.82f - 0.05f * (float) Math.sin(t * 6.283f)), sy + 30, 18 + i * 12, alpha(acc, 0.018f));
        for (int i = 5; i > 0; i--) circle(g, sx + sw * 0.15f, sy + sh - 20, 14 + i * 12, alpha(0xFF2A5BFF, 0.015f));
        // ดาว
        Random r = new Random(77);
        for (int i = 0; i < 40; i++) {
            int px = sx + 4 + r.nextInt(Math.max(1, sw - 8)), py = sy + 4 + r.nextInt(Math.max(1, sh - 8));
            float tw = 0.3f + 0.7f * (float) Math.abs(Math.sin(System.currentTimeMillis() / 900.0 + i));
            g.fill(px, py, px + 1, py + 1, alpha(0xFFB8ECFF, 0.35f * tw));
        }
        g.fill(sx, sy, sx + sw, sy + 1, alpha(acc, 0.7f));
        g.fill(sx, sy + sh - 1, sx + sw, sy + sh, 0x334FC3F7);
    }

    private String title() {
        return switch (app) {
            case HOME -> "";
            case IG -> "IG";
            case COMPOSE -> "สร้างโพสต์";
            case COMMENTS -> "ความคิดเห็น";
            case STORY -> "สตอรี่";
            case PHONE -> "โทรศัพท์";
            case CHATS -> "ข้อความ";
            case CHAT -> { CompoundTag c = conv(); yield c != null ? c.getString("title") : dmTitle; }
            case GROUP_NEW -> "สร้างกลุ่ม";
            case CONTACTS -> "รายชื่อ";
            case CONTACT_EDIT -> editNum == null ? "เพิ่มรายชื่อ" : "แก้ไขรายชื่อ";
            case SETTINGS -> "ตั้งค่า";
            case SCANNER -> "Scanner";
            case SCAN_CARD -> "ผลการสแกน";
            case ADMIN -> "ฐานข้อมูลผู้เล่น";
            case ADMIN_EDIT -> "แก้ไข: " + (editCard != null ? editCard.getString("mc") : "");
        };
    }

    private void drawStatusBar(GuiGraphics g, int mx, int my) {
        int y = sy + 4;
        LocalTime now = LocalTime.now();
        text(g, font, String.format("%02d:%02d", now.getHour(), now.getMinute()), sx + 8, y, TEXT, 0.75f);
        text(g, font, "CELESTIX", sx + sw / 2f - font.width("CELESTIX") * 0.32f, y, DIM, 0.65f);
        int rx = sx + sw - 8;
        // แบต
        rrect(g, rx - 14, y, 12, 6, 1, 0xAAEAF4FF);
        g.fill(rx - 13, y + 1, rx - 5, y + 5, GREEN);
        g.fill(rx - 2, y + 2, rx - 1, y + 4, 0xAAEAF4FF);
        for (int i = 0; i < 4; i++) g.fill(rx - 30 + i * 3, y + 6 - i * 2, rx - 28 + i * 3, y + 7, i < 3 ? TEXT : DIM);
    }

    private void drawHeader(GuiGraphics g, int mx, int my) {
        int y = sy + 15;
        int bx = sx + 8;
        boolean hov = mx >= bx && mx < bx + 18 && my >= y && my < y + 18;
        circle(g, bx + 9, y + 9, 9, hov ? 0x334FC3F7 : 0x1AFFFFFF);
        g.drawString(font, "‹", bx + 7, y + 5, hov ? TEXT : ICE, false);
        hits.add(new Hit(bx, y, 18, 18, false, this::back));
        String t = fit(font, title(), (int) ((sw - 130) / 1.3f));
        text(g, font, t, bx + 24, y + 4, TEXT, 1.3f);
        float k = Math.min(1f, (System.currentTimeMillis() - appAt) / 250f);
        g.fill(bx + 24, y + 17, bx + 24 + (int) (Math.min(font.width(t) * 1.3f, 40) * k), y + 18, accent());
    }

    private void drawFooter(GuiGraphics g, int mx, int my) {
        if (app == App.COMMENTS || app == App.CHAT) {
            int bx = cx + cw - 20, by = fieldY;
            boolean hov = mx >= bx && mx < bx + 20 && my >= by && my < by + 19;
            circle(g, bx + 10, by + 9.5f, 9.5f, hov ? lighten(accent()) : accent());
            g.drawString(font, "➤", bx + 6, by + 6, 0xFFFFFFFF, false);
            hits.add(new Hit(bx, by, 20, 19, false, this::submit));
        } else if (app == App.GROUP_NEW) {
            btn(g, cx + cw - 96, cy + ch - 19, 96, 18, "สร้างกลุ่ม", S_PRIMARY, this::submit, mx, my, false);
        }
    }

    // ---------- ตัวช่วยวาด ----------
    private void btn(GuiGraphics g, int x, int y, int w, int h, String label, int style, Runnable r, int mx, int my, boolean clip) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h && (!clip || (my >= cy && my < cy + clipH));
        int rad = h / 2;
        switch (style) {
            case S_GOOD -> rgrad(g, x, y, w, h, rad, hov ? 0xFF4BE896 : 0xFF3DDC84, hov ? 0xFF22A862 : 0xFF1C9455);
            case S_DANGER -> rgrad(g, x, y, w, h, rad, hov ? 0xFFFF7088 : 0xFFFF5470, hov ? 0xFFD03050 : 0xFFB82745);
            case S_GHOST -> { rrect(g, x, y, w, h, rad, hov ? 0x334FC3F7 : 0x1AFFFFFF); }
            case S_IG -> rdiag(g, x, y, w, h, rad, 0xFF833AB4, 0xFFFCAF45);
            default -> rgrad(g, x, y, w, h, rad, hov ? lighten(accent()) : accent(), Ui.lerp(accent(), 0xFF0A1220, 0.35f));
        }
        String l = fit(font, label, w - 8);
        g.drawCenteredString(font, l, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, w, h, clip, r));
    }

    private static int lighten(int c) { return Ui.lerp(c, 0xFFFFFFFF, 0.18f); }

    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, true, r)); }

    private boolean hover(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h && my >= cy && my < cy + clipH;
    }

    private void card(GuiGraphics g, int x, int y, int w, int h, boolean hov) {
        rrect(g, x, y, w, h, 6, hov ? CARD_HI : CARD);
    }

    private static final int[][] AVATAR = {{0xFF4FC3F7, 0xFF2A6BFF}, {0xFFE1306C, 0xFF833AB4}, {0xFF3DDC84, 0xFF0F9E8A}, {0xFFFFB547, 0xFFFF6B3D},
            {0xFFB388FF, 0xFF5E4BFF}, {0xFFFF7A59, 0xFFE1306C}, {0xFF26C6DA, 0xFF2A6BFF}, {0xFFF06292, 0xFFFFB547}};

    private void avatar(GuiGraphics g, int x, int y, int size, String name) {
        int[] c = AVATAR[Math.floorMod(name.hashCode(), AVATAR.length)];
        float r = size / 2f;
        for (int i = 0; i < size; i++) {
            double dy = i - r + 0.5;
            double hw = Math.sqrt(Math.max(0, r * r - dy * dy));
            g.fill(Math.round(x + r - (float) hw), y + i, Math.round(x + r + (float) hw), y + i + 1, Ui.lerp(c[0], c[1], i / (float) size));
        }
        String ini = name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        float sc = size >= 30 ? 1.6f : 1f;
        textC(g, font, ini, x + r, y + r - 4 * sc, 0xFFFFFFFF, sc);
    }

    private void image(GuiGraphics g, ImageCache.Img img, int x, int y, int w, int h) {
        g.blit(img.id(), x, y, w, h, 0, 0, img.w(), img.h(), img.w(), img.h());
    }

    private void imageFit(GuiGraphics g, ImageCache.Img img, int x, int y, int w, int h) {
        float k = Math.min(w / (float) img.w(), h / (float) img.h());
        int iw = Math.max(1, (int) (img.w() * k)), ih = Math.max(1, (int) (img.h() * k));
        image(g, img, x + (w - iw) / 2, y + (h - ih) / 2, iw, ih);
    }

    private List<FormattedCharSequence> wrap(String s, int w) {
        return font.split(Component.literal(s), Math.max(10, w));
    }

    private void scrollBy(int d) {
        int max = Math.max(0, contentH - clipH);
        scroll = Math.max(0, Math.min(max, scroll + d));
        if (app == App.CHAT) stickBottom = scroll >= max;
    }

    private void endContent(int bottom) {
        contentH = bottom - cy + scroll + 6;
        int max = Math.max(0, contentH - clipH);
        if (scroll > max) scroll = max;
        if (max > 0) {
            int barH = Math.max(14, clipH * clipH / contentH);
            scrollbar = new int[]{cx + cw, cy + (clipH - barH) * scroll / max, barH};
        } else scrollbar = null;
    }

    private void empty(GuiGraphics g, int y, String a, String b) {
        int mid = cx + cw / 2;
        ring(g, mid, y + 14, 12, 1.5f, alpha(accent(), 0.6f));
        textC(g, font, "·", mid, y + 10, accent(), 1f);
        textC(g, font, a, mid, y + 32, TEXT, 1f);
        if (b != null) textC(g, font, b, mid, y + 44, SUB, 0.85f);
    }

    // ---------- HOME ----------
    private void renderHome(GuiGraphics g, int mx, int my) {
        scrollbar = null;
        CompoundTag st = DatapadClient.state;
        LocalTime now = LocalTime.now();
        LocalDate d = LocalDate.now();
        int lx = cx + 4;
        text(g, font, String.format("%02d:%02d", now.getHour(), now.getMinute()), lx, cy + 10, TEXT, 3.2f);
        text(g, font, "วัน" + DAYS[d.getDayOfWeek().getValue() - 1] + " " + d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1], lx + 2, cy + 40, ICE, 1f);

        // วิดเจ็ต
        int wy = cy + 58, ww = Math.max(90, Math.min(150, cw - (4 * (cw < 330 ? 32 : 38) + 3 * (cw < 330 ? 9 : 12)) - 20));
        rrect(g, lx, wy, ww, 44, 8, CARD);
        avatar(g, lx + 6, wy + 7, 30, st.getString("name").isEmpty() ? "?" : st.getString("name"));
        g.drawString(font, fit(font, st.getString("name"), ww - 46), lx + 42, wy + 9, TEXT, false);
        text(g, font, st.getString("num").isEmpty() ? "กำลังเชื่อมต่อ…" : st.getString("num"), lx + 42, wy + 22, SUB, 0.85f);
        hit(lx, wy, ww, 44, () -> setApp(App.SETTINGS));
        long missed = list("calls").stream().filter(c -> c.getBoolean("missed") && !c.getBoolean("out")
                && DatapadClient.now() - c.getLong("t") < 3600_000L).count();
        int wy2 = wy + 50;
        rrect(g, lx, wy2, ww, 30, 8, CARD);
        if (DatapadClient.callState != CallManager.IDLE) {
            circle(g, lx + 12, wy2 + 15, 4, GREEN);
            g.drawString(font, "กลับไปที่สาย", lx + 22, wy2 + 11, GREEN, false);
            hit(lx, wy2, ww, 30, () -> setApp(App.PHONE));
        } else if (missed > 0) {
            circle(g, lx + 12, wy2 + 15, 4, RED);
            g.drawString(font, "สายที่ไม่ได้รับ " + missed + " สาย", lx + 22, wy2 + 11, TEXT, false);
            hit(lx, wy2, ww, 30, () -> { phoneRecent = true; setApp(App.PHONE); });
        } else {
            star(g, lx + 12, wy2 + 15, 5, CYAN);
            g.drawString(font, "ไม่มีการแจ้งเตือน", lx + 22, wy2 + 11, SUB, false);
        }

        boolean isOp = st.getBoolean("op");
        String[] names = {"IG", "โทร", "ข้อความ", "รายชื่อ", "กล้อง", "ตั้งค่า", "Scanner", "ฐานข้อมูล"};
        App[] targets = {App.IG, App.PHONE, App.CHATS, App.CONTACTS, null, App.SETTINGS, App.SCANNER, App.ADMIN};
        int n = isOp ? 8 : 7;
        int tile = cw < 330 ? 32 : 38, gap = cw < 330 ? 9 : 12;
        int gridW = 4 * tile + 3 * gap;
        int gx = cx + cw - gridW - 6, gy = cy + Math.max(6, (ch - (2 * tile + gap + 22)) / 2);
        for (int i = 0; i < n; i++) {
            int tx = gx + (i % 4) * (tile + gap), ty = gy + (i / 4) * (tile + gap + 10);
            boolean hov = mx >= tx && mx < tx + tile && my >= ty && my < ty + tile;
            float appear = Math.min(1f, Math.max(0f, (System.currentTimeMillis() - openedAt - 500 - i * 40) / 220f));
            int lift = (int) ((1 - appear) * 8) + (hov ? 2 : 0);
            if (hov) rrect(g, tx - 2, ty - lift - 2 + 2, tile + 4, tile + 4, 12, alpha(0xFFFFFFFF, 0.08f));
            appIcon(g, i, tx, ty - lift, tile);
            textC(g, font, names[i], tx + tile / 2f, ty + tile + 4, hov ? TEXT : SUB, 0.85f);
            App t = targets[i];
            hit(tx, ty, tile, tile + 12, t == null ? DatapadClient::startCapture : () -> setApp(t));
        }
        contentH = ch;
    }

    private void appIcon(GuiGraphics g, int i, int x, int y, int s) {
        int r = 10;
        switch (i) {
            case 0 -> { // IG
                rdiag(g, x, y, s, s, r, 0xFF833AB4, 0xFFFCAF45);
                ringRect(g, x + 9, y + 9, s - 18, s - 18, 6, 2, 0xFFFFFFFF);
                ring(g, x + s / 2f, y + s / 2f, 6, 2, 0xFFFFFFFF);
                circle(g, x + s - 13.5f, y + 13.5f, 1.5f, 0xFFFFFFFF);
            }
            case 1 -> { // โทร
                rgrad(g, x, y, s, s, r, 0xFF5BF0A0, 0xFF16A35A);
                handset(g, x + s / 2f, y + s / 2f, 1f, 0xFFFFFFFF);
            }
            case 2 -> { // ข้อความ
                rgrad(g, x, y, s, s, r, 0xFF6EA8FF, 0xFF2A5BFF);
                rrect(g, x + 8, y + 10, s - 16, s - 20, 6, 0xFFFFFFFF);
                for (int k = 0; k < 4; k++) g.fill(x + 12, y + s - 11 + k, x + 16 - k, y + s - 10 + k, 0xFFFFFFFF);
                for (int k = 0; k < 3; k++) circle(g, x + 13.5f + k * 5.5f, y + s / 2f - 1, 1.6f, 0xFF2A5BFF);
            }
            case 3 -> { // รายชื่อ
                rgrad(g, x, y, s, s, r, 0xFFFFC870, 0xFFFF8A3D);
                circle(g, x + s / 2f, y + 14, 5.5f, 0xFFFFFFFF);
                rrect(g, x + 9, y + 22, s - 18, 10, 5, 0xFFFFFFFF);
            }
            case 4 -> { // กล้อง
                rgrad(g, x, y, s, s, r, 0xFF5D6B7C, 0xFF2B333D);
                rrect(g, x + 7, y + 12, s - 14, s - 20, 4, 0xFFEAF4FF);
                rrect(g, x + 13, y + 9, 9, 4, 1, 0xFFEAF4FF);
                circle(g, x + s / 2f, y + s / 2f + 2, 6.5f, 0xFF2B333D);
                circle(g, x + s / 2f, y + s / 2f + 2, 4f, 0xFF4FC3F7);
                circle(g, x + s / 2f - 1, y + s / 2f + 1, 1.2f, 0xFFFFFFFF);
            }
            case 6 -> { // Scanner
                rgrad(g, x, y, s, s, r, 0xFF3DE0C8, 0xFF0B6E7A);
                float c = s / 2f;
                ring(g, x + c, y + c, s * 0.3f, 2f, 0xFFFFFFFF);
                g.fill(x + (int) c - 1, y + 6, x + (int) c + 1, y + 12, 0xFFFFFFFF);
                g.fill(x + (int) c - 1, y + s - 12, x + (int) c + 1, y + s - 6, 0xFFFFFFFF);
                g.fill(x + 6, y + (int) c - 1, x + 12, y + (int) c + 1, 0xFFFFFFFF);
                g.fill(x + s - 12, y + (int) c - 1, x + s - 6, y + (int) c + 1, 0xFFFFFFFF);
                circle(g, x + c, y + c, 2.5f, 0xFFFFFFFF);
            }
            case 7 -> { // ฐานข้อมูล (OP)
                rgrad(g, x, y, s, s, r, 0xFFFFC870, 0xFFB86A00);
                for (int k = 0; k < 3; k++) rrect(g, x + 9, y + 8 + k * 8, s - 18, 6, 3, k == 0 ? 0xFFFFFFFF : 0xDDFFFFFF);
                text(g, font, "OP", x + s - 15, y + s - 10, 0xFF5A3300, 0.7f);
            }
            default -> { // ตั้งค่า
                rgrad(g, x, y, s, s, r, 0xFFB79CFF, 0xFF5B3FD9);
                float c = s / 2f;
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4;
                    circle(g, x + c + (float) Math.cos(a) * 9, y + c + (float) Math.sin(a) * 9, 3f, 0xFFFFFFFF);
                }
                circle(g, x + c, y + c, 8.5f, 0xFFFFFFFF);
                circle(g, x + c, y + c, 3.5f, 0xFF7A5CF0);
            }
        }
        g.fill(x + r, y, x + s - r, y + 1, 0x44FFFFFF);
    }

    private static void ringRect(GuiGraphics g, int x, int y, int w, int h, int r, int t, int col) {
        rrect(g, x, y, w, t, 0, col);
        rrect(g, x, y + h - t, w, t, 0, col);
        rrect(g, x, y, t, h, 0, col);
        rrect(g, x + w - t, y, t, h, 0, col);
    }

    private static void handset(GuiGraphics g, float cx, float cy, float k, int col) {
        int s = Math.round(6 * k);
        rrect(g, Math.round(cx - 9 * k), Math.round(cy - 9 * k), s, Math.round(7 * k), 2, col);
        rrect(g, Math.round(cx + 3 * k), Math.round(cy + 3 * k), Math.round(7 * k), s, 2, col);
        for (int i = 0; i < Math.round(10 * k); i++)
            g.fill(Math.round(cx - 7 * k) + i, Math.round(cy - 3 * k) + i, Math.round(cx - 3 * k) + i, Math.round(cy) + i, col);
    }

    // ---------- SCANNER ----------
    void onScan(CompoundTag t) {
        scanning = false;
        if (t.getBoolean("edit")) {
            editCard = t;
            app = App.ADMIN_EDIT; scroll = 0; appAt = System.currentTimeMillis();
            if (minecraft != null) buildWidgets(false);
        } else {
            scanCard = t;
            setApp(App.SCAN_CARD);
        }
    }

    void startScanWait() { scanning = true; scanCard = null; }

    private void face(GuiGraphics g, CompoundTag c, int x, int y, int size) {
        net.minecraft.client.multiplayer.PlayerInfo info = null;
        if (c.hasUUID("id") && Minecraft.getInstance().getConnection() != null)
            info = Minecraft.getInstance().getConnection().getPlayerInfo(c.getUUID("id"));
        if (info != null) {
            rrect(g, x - 1, y - 1, size + 2, size + 2, 3, 0x553DE0C8);
            net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g, info.getSkinLocation(), x, y, size);
        } else avatar(g, x, y, size, c.getString("mc").isEmpty() ? "?" : c.getString("mc"));
    }

    private void renderScanner(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        int bwid = Math.min(cw, 220), bx = cx + (cw - bwid) / 2;
        rgrad(g, bx, y, bwid, 46, 10, 0xE01A5A60, 0xE00B2A36);
        float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 300.0);
        ring(g, bx + 24, y + 23, 12, 2f, alpha(0xFF3DE0C8, 0.6f + 0.4f * pulse));
        circle(g, bx + 24, y + 23, 3, 0xFFFFFFFF);
        g.drawString(font, "สแกนผู้เล่น", bx + 44, y + 12, TEXT, false);
        text(g, font, "เล็งไปที่คนที่อยากรู้จัก แล้วกดถ่าย", bx + 44, y + 25, SUB, 0.75f);
        boolean hov = hover(mx, my, bx, y, bwid, 46);
        if (hov) rrect(g, bx, y, bwid, 46, 10, 0x18FFFFFF);
        hit(bx, y, bwid, 46, () -> Minecraft.getInstance().setScreen(new ScannerScreen()));
        y += 54;
        List<CompoundTag> dex = list("dex");
        y = section(g, y, "สมุดสแกน (" + dex.size() + ")");
        if (dex.isEmpty()) { empty(g, y + 4, "ยังไม่มีใครในสมุด", "สแกนแล้วกด \"เก็บ\" เพื่อสะสมไว้"); y += 64; }
        int cols = cw >= 300 ? 2 : 1, cwid = (cw - (cols - 1) * 6) / cols;
        for (int i = 0; i < dex.size(); i++) {
            CompoundTag c = dex.get(i);
            int x = cx + (i % cols) * (cwid + 6), yy = y + (i / cols) * 40;
            boolean h = hover(mx, my, x, yy, cwid, 36);
            card(g, x, yy, cwid, 36, h);
            face(g, c, x + 6, yy + 6, 24);
            String title = c.contains("name") ? c.getString("name") : c.getString("mc");
            g.drawString(font, fit(font, title, cwid - 44), x + 36, yy + 7, TEXT, false);
            String sub = c.contains("race") ? c.getString("race") : "@" + c.getString("mc");
            text(g, font, fit(font, sub, (int) ((cwid - 44) / 0.75f)), x + 36, yy + 20, SUB, 0.75f);
            CompoundTag cc = c;
            hit(x, yy, cwid, 36, () -> { scanCard = cc.copy(); scanCard.putBoolean("saved", true); setApp(App.SCAN_CARD); });
        }
        y += ((dex.size() + cols - 1) / cols) * 40;
        endContent(y);
    }

    private void renderScanCard(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        if (scanCard == null) {
            empty(g, y + 20, scanning ? "กำลังวิเคราะห์…" : "ยังไม่มีผลการสแกน", scanning ? "กำลังดึงข้อมูลจากฐานข้อมูล Celestix" : null);
            endContent(y + 80);
            return;
        }
        CompoundTag c = scanCard;
        int w = Math.min(cw, 300), x = cx + (cw - w) / 2;
        // หัวการ์ด
        rgrad(g, x, y, w, 52, 10, 0xE01A5A60, 0xE0101C2C);
        face(g, c, x + 10, y + 10, 32);
        String title = c.contains("name") ? c.getString("name") : c.getString("mc");
        text(g, font, fit(font, title, (int) ((w - 60) / 1.3f)), x + 50, y + 11, TEXT, 1.3f);
        text(g, font, "@" + c.getString("mc"), x + 50, y + 28, 0xFF3DE0C8, 0.8f);
        float k = Math.min(1f, (System.currentTimeMillis() - appAt) / 600f);
        g.fill(x + 10, y + 47, x + 10 + (int) ((w - 20) * k), y + 48, 0xFF3DE0C8);
        y += 58;
        String[] keys = com.example.isekaistatus.datapad.ScannerData.FIELDS;
        boolean any = false;
        for (int i = 1; i < keys.length; i++) {
            if (!c.contains(keys[i])) continue;
            any = true;
            String v = c.getString(keys[i]);
            if (i == keys.length - 1 || i == 8) {
                text(g, font, PROF_LABEL[i], x + 4, y + 2, SUB, 0.75f);
                y += 11;
                List<FormattedCharSequence> lines = wrap(v, w - 12);
                rrect(g, x, y, w, lines.size() * 10 + 8, 6, CARD);
                for (int l = 0; l < lines.size(); l++) g.drawString(font, lines.get(l), x + 6, y + 4 + l * 10, TEXT, false);
                y += lines.size() * 10 + 12;
            } else {
                rrect(g, x, y, w, 16, 5, CARD);
                text(g, font, PROF_LABEL[i], x + 6, y + 5, SUB, 0.75f);
                String fv = fit(font, v, w - 100);
                g.drawString(font, fv, x + w - 6 - font.width(fv), y + 4, TEXT, false);
                y += 19;
            }
        }
        if (!any) { textC(g, font, "ไม่มีข้อมูลในระบบ", x + w / 2f, y + 6, SUB, 0.9f); y += 22; }
        y += 4;
        boolean saved = c.getBoolean("saved");
        if (!saved && c.hasUUID("id")) {
            btn(g, x, y, w, 18, "เก็บลงสมุด", S_PRIMARY, () -> {
                CompoundTag a = new CompoundTag(); a.putUUID("id", c.getUUID("id"));
                DatapadClient.op("dex_save", a); c.putBoolean("saved", true);
            }, mx, my, true);
        } else if (c.hasUUID("id")) {
            btn(g, x, y, w, 18, "ลบออกจากสมุด", S_DANGER, () -> {
                CompoundTag a = new CompoundTag(); a.putUUID("id", c.getUUID("id"));
                DatapadClient.op("dex_del", a); setApp(App.SCANNER);
            }, mx, my, true);
        }
        y += 24;
        endContent(y);
    }

    private void renderAdmin(GuiGraphics g, int mx, int my) {
        if (!DatapadClient.state.getBoolean("op")) { empty(g, cy + 20, "เฉพาะ OP เท่านั้น", null); return; }
        int y = cy + 2;
        text(g, font, "เพิ่ม / แก้ไขข้อมูลด้วย ID Minecraft", cx, y, SUB, 0.75f);
        btn(g, fieldX + fieldW + 6, fieldY, Math.min(70, cx + cw - fieldX - fieldW - 6), 20, "เปิด", S_PRIMARY, () -> {
            if (input == null || input.getValue().isBlank()) return;
            CompoundTag a = new CompoundTag(); a.putString("mc", input.getValue().trim());
            DatapadClient.op("prof_get", a);
        }, mx, my, false);
        int top = cy + 42;
        int savedClip = clipH;
        y = top - scroll;
        List<CompoundTag> ps = list("profiles");
        y = section(g, y, "มีข้อมูลแล้ว (" + ps.size() + ")");
        if (ps.isEmpty()) { text(g, font, "ยังไม่มี — พิมพ์ ID ด้านบนแล้วกดเปิด", cx + 4, y + 4, DIM, 0.8f); y += 20; }
        for (CompoundTag c : ps) {
            if (y + 22 > top && y < cy + clipH) {
                boolean h = hover(mx, my, cx, y, cw, 20) && my >= top;
                card(g, cx, y, cw, 20, h);
                String label = c.getString("mc") + (c.getString("name").isEmpty() ? "" : "  —  " + c.getString("name"));
                g.drawString(font, fit(font, label, cw - 70), cx + 8, y + 6, TEXT, false);
                text(g, font, "แก้ไข ›", cx + cw - 40, y + 7, 0xFFFFB547, 0.8f);
                if (my >= top) hit(cx, y, cw, 20, () -> { CompoundTag a = new CompoundTag(); a.putString("mc", c.getString("mc")); DatapadClient.op("prof_get", a); });
            }
            y += 23;
        }
        endContent(y);
        clipH = savedClip;
    }

    private void renderAdminEdit(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < profRects.size(); i++) {
            int[] r = profRects.get(i);
            text(g, font, PROF_LABEL[i], r[0] - 50, r[1] + 6, SUB, 0.72f);
        }
        int y = profRects.isEmpty() ? cy : profRects.get(profRects.size() - 1)[1] + 24;
        int bw = (cw - 6) / 2;
        btn(g, cx, y, bw, 18, "บันทึก", S_PRIMARY, () -> {
            if (editCard == null) return;
            CompoundTag a = new CompoundTag();
            a.putUUID("id", editCard.getUUID("id")); a.putString("mc", editCard.getString("mc"));
            String[] keys = com.example.isekaistatus.datapad.ScannerData.FIELDS;
            for (int i = 0; i < keys.length && i < profFields.size(); i++) a.putString(keys[i], profFields.get(i).getValue());
            DatapadClient.op("prof_set", a);
            setApp(App.ADMIN);
        }, mx, my, false);
        btn(g, cx + bw + 6, y, bw, 18, "ลบข้อมูลทั้งหมด", S_DANGER, () -> {
            if (editCard == null) return;
            CompoundTag a = new CompoundTag(); a.putUUID("id", editCard.getUUID("id"));
            DatapadClient.op("prof_del", a);
            setApp(App.ADMIN);
        }, mx, my, false);
        text(g, font, "ช่องที่เว้นว่างจะไม่แสดงตอนคนอื่นสแกน", cx, y + 22, DIM, 0.72f);
        contentH = ch;
    }

    // ---------- IG ----------
    private Map<String, List<CompoundTag>> storiesByAuthor() {
        Map<String, List<CompoundTag>> m = new LinkedHashMap<>();
        for (CompoundTag s : list("stories")) m.computeIfAbsent(s.getString("aid"), k -> new ArrayList<>()).add(s);
        return m;
    }

    private void renderIg(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        // สตอรี่
        int sxp = cx + 2;
        String myName = DatapadClient.state.getString("name");
        avatar(g, sxp + 2, y + 2, 26, myName.isEmpty() ? "?" : myName);
        circle(g, sxp + 25, y + 25, 5.5f, 0xFF0B1628);
        circle(g, sxp + 25, y + 25, 4.5f, CYAN);
        textC(g, font, "+", sxp + 25.5f, y + 21, 0xFFFFFFFF, 1f);
        textC(g, font, "สตอรี่คุณ", sxp + 15, y + 34, SUB, 0.7f);
        hit(sxp, y, 30, 42, () -> openCompose(null));
        sxp += 40;
        for (Map.Entry<String, List<CompoundTag>> e : storiesByAuthor().entrySet()) {
            if (sxp > cx + cw - 32) break;
            List<CompoundTag> st = e.getValue();
            String name = st.get(0).getString("author");
            gradRing(g, sxp + 15, y + 15, 15, 2f, 0xFFFCAF45, 0xFF833AB4);
            avatar(g, sxp + 3, y + 3, 24, name);
            textC(g, font, fit(font, name, 46), sxp + 15, y + 34, ICE, 0.7f);
            hit(sxp, y, 30, 42, () -> openStories(st));
            sxp += 38;
        }
        btn(g, cx + cw - 66, y + 8, 64, 16, "+ โพสต์", S_IG, () -> openCompose(null), mx, my, true);
        y += 46;

        List<CompoundTag> posts = list("posts");
        if (posts.isEmpty()) { empty(g, y + 6, "ยังไม่มีโพสต์", "กด + โพสต์ เพื่อลงรูปแรกของเซิร์ฟ"); y += 70; }
        boolean op = DatapadClient.state.getBoolean("op");
        int cardW = Math.min(cw - 4, 300), cardX = cx + (cw - cardW) / 2;
        for (CompoundTag p : posts) {
            String author = p.getString("author");
            int id = p.getInt("id");
            ImageCache.Img img = ImageCache.get(p.getString("img"));
            int iw = cardW - 12;
            int ih = img != null ? Math.min(180, iw * img.h() / img.w()) : 110;
            String cap = p.getString("cap");
            List<FormattedCharSequence> capLines = cap.isEmpty() ? List.of() : wrap(author + "  " + cap, cardW - 16);
            int cardH = 24 + ih + 22 + capLines.size() * 10 + 8;
            card(g, cardX, y, cardW, cardH, false);
            gradRing(g, cardX + 14, y + 12, 8.5f, 1.2f, 0xFFFCAF45, 0xFF833AB4);
            avatar(g, cardX + 7, y + 5, 14, author);
            g.drawString(font, author, cardX + 27, y + 4, TEXT, false);
            text(g, font, ago(p.getLong("t")), cardX + 27, y + 14, DIM, 0.75f);
            if (p.getBoolean("mine"))
                btn(g, cardX + cardW - 34, y + 5, 28, 13, "ลบ", S_GHOST, () -> { CompoundTag d = new CompoundTag(); d.putInt("id", id); DatapadClient.op("post_del", d); }, mx, my, true);
            int iy = y + 24, ix = cardX + 6;
            rrect(g, ix, iy, iw, ih, 4, 0xFF05080D);
            if (img != null) imageFit(g, img, ix, iy, iw, ih);
            else textC(g, font, "กำลังโหลดรูป…", ix + iw / 2f, iy + ih / 2f - 4, SUB, 1f);
            boolean liked = p.getBoolean("liked");
            long since = System.currentTimeMillis() - lastImgClick;
            if (lastImgId == id && since < 600 && liked) {
                float a = 1f - since / 600f;
                textC(g, font, "❤", ix + iw / 2f, iy + ih / 2f - 10, alpha(0xFFFFFFFF, a), 2.6f + (1 - a));
            }
            hits.add(new Hit(ix, iy, iw, ih, true, () -> {
                if (System.currentTimeMillis() - lastImgClick < 350 && lastImgId == id && !p.getBoolean("liked")) like(id);
                lastImgClick = System.currentTimeMillis();
                lastImgId = id;
            }));
            int ay = iy + ih + 6;
            String heart = liked ? "❤" : "♡";
            text(g, font, heart, cardX + 8, ay - 1, liked ? RED : TEXT, 1.3f);
            g.drawString(font, String.valueOf(p.getInt("likes")), cardX + 21, ay, TEXT, false);
            hit(cardX + 6, ay - 3, 30, 14, () -> like(id));
            int cmn = p.getList("cm", Tag.TAG_COMPOUND).size();
            int cmx = cardX + 46;
            rrect(g, cmx, ay - 1, 9, 7, 3, TEXT);
            g.fill(cmx + 2, ay + 6, cmx + 4, ay + 8, TEXT);
            g.drawString(font, String.valueOf(cmn), cmx + 13, ay, TEXT, false);
            hit(cmx - 2, ay - 3, 34, 14, () -> { postId = id; setApp(App.COMMENTS); });
            int ty = ay + 14;
            for (FormattedCharSequence line : capLines) { g.drawString(font, line, cardX + 8, ty, 0xFFC9D6E2, false); ty += 10; }
            y += cardH + 8;
        }
        endContent(y);
    }

    private void like(int id) {
        CompoundTag d = new CompoundTag();
        d.putInt("id", id);
        DatapadClient.op("post_like", d);
    }

    private void openStories(List<CompoundTag> st) {
        storyQueue.clear();
        storyQueue.addAll(st);
        storyIdx = 0;
        storyStart = System.currentTimeMillis();
        setApp(App.STORY);
    }

    private void nextStory() {
        storyIdx++;
        storyStart = System.currentTimeMillis();
        if (storyIdx >= storyQueue.size()) setApp(App.IG);
    }

    private void renderStory(GuiGraphics g, int mx, int my) {
        scrollbar = null;
        if (storyQueue.isEmpty() || storyIdx >= storyQueue.size()) { setApp(App.IG); return; }
        CompoundTag s = storyQueue.get(storyIdx);
        g.fill(sx + 1, sy + 14, sx + sw - 1, sy + sh - 1, 0xFF000000);
        ImageCache.Img img = ImageCache.get(s.getString("img"));
        if (img != null) imageFit(g, img, cx, cy + 16, cw, ch - 16);
        else textC(g, font, "กำลังโหลด…", cx + cw / 2f, cy + ch / 2f, SUB, 1f);
        g.fillGradient(cx - 8, cy, cx + cw + 8, cy + 30, 0xAA000000, 0x00000000);
        float prog = Math.min(1f, (System.currentTimeMillis() - storyStart) / 5000f);
        int n = storyQueue.size(), seg = (cw - (n - 1) * 3) / n;
        for (int i = 0; i < n; i++) {
            int bx = cx + i * (seg + 3);
            rrect(g, bx, cy + 2, seg, 2, 1, 0x55FFFFFF);
            float f = i < storyIdx ? 1f : i == storyIdx ? prog : 0f;
            rrect(g, bx, cy + 2, Math.max(1, (int) (seg * f)), 2, 1, 0xFFFFFFFF);
        }
        gradRing(g, cx + 9, cy + 15, 8, 1.2f, 0xFFFCAF45, 0xFF833AB4);
        avatar(g, cx + 3, cy + 9, 12, s.getString("author"));
        g.drawString(font, s.getString("author"), cx + 22, cy + 11, 0xFFFFFFFF, true);
        text(g, font, ago(s.getLong("t")), cx + 26 + font.width(s.getString("author")), cy + 12, 0xCCFFFFFF, 0.75f);
        // ปุ่มกลับ
        hits.add(new Hit(sx + 2, sy + 2, 30, 12, false, this::back));
        hit(cx, cy + 20, cw / 3, ch - 20, () -> { if (storyIdx > 0) { storyIdx--; storyStart = System.currentTimeMillis(); } });
        hit(cx + cw / 3, cy + 20, cw - cw / 3, ch - 20, this::nextStory);
        if (s.getBoolean("mine")) {
            int id = s.getInt("id");
            btn(g, cx + cw - 34, cy + 9, 32, 13, "ลบ", S_DANGER, () -> {
                CompoundTag d = new CompoundTag(); d.putInt("id", id); DatapadClient.op("story_del", d); setApp(App.IG);
            }, mx, my, true);
        }
        contentH = ch;
    }

    private void renderCompose(GuiGraphics g, int mx, int my) {
        scrollbar = null;
        int boxH = ch - 50;
        if (composeTex != null) {
            rrect(g, cx, cy, cw, boxH, 6, 0xFF000000);
            imageFit(g, composeTex, cx + 2, cy + 2, cw - 4, boxH - 4);
        } else {
            rrect(g, cx, cy, cw, boxH, 8, 0x22FFFFFF);
            long t = System.currentTimeMillis() / 90;
            int per = 2 * (cw + boxH);
            for (int k = 0; k < per; k += 10) {
                int pos = (int) ((k + t) % per);
                int px, py;
                if (pos < cw) { px = cx + pos; py = cy; }
                else if (pos < cw + boxH) { px = cx + cw - 1; py = cy + pos - cw; }
                else if (pos < 2 * cw + boxH) { px = cx + cw - (pos - cw - boxH); py = cy + boxH - 1; }
                else { px = cx; py = cy + boxH - (pos - 2 * cw - boxH); }
                g.fill(px, py, px + 4, py + 1, alpha(PINK, 0.8f));
                g.fill(px, py, px + 1, py + 4, alpha(PINK, 0.8f));
            }
            int mid = cx + cw / 2;
            float bob = (float) Math.sin(System.currentTimeMillis() / 300.0) * 2;
            rdiag(g, mid - 14, cy + boxH / 2 - 40 + (int) bob, 28, 28, 8, 0xFF833AB4, 0xFFFCAF45);
            textC(g, font, "↓", mid, cy + boxH / 2f - 34 + bob, 0xFFFFFFFF, 1.6f);
            textC(g, font, "ลากไฟล์รูปจากคอมมาวางตรงนี้", mid, cy + boxH / 2f - 4, TEXT, 1f);
            textC(g, font, "PNG • JPG • BMP • GIF", mid, cy + boxH / 2f + 8, SUB, 0.8f);
            btn(g, mid - 56, cy + boxH / 2 + 22, 112, 18, "ถ่ายรูปด้วยกล้อง", S_GHOST, DatapadClient::startCapture, mx, my, true);
        }
        int by = cy + ch - 19, bw = (cw - 8) / 3;
        btn(g, cx, by, bw, 18, "ถ่ายใหม่", S_GHOST, DatapadClient::startCapture, mx, my, true);
        btn(g, cx + bw + 4, by, bw, 18, "ลงสตอรี่", S_GHOST, () -> upload(1), mx, my, true);
        btn(g, cx + 2 * (bw + 4), by, bw, 18, "แชร์โพสต์", S_IG, () -> upload(0), mx, my, true);
        contentH = ch;
    }

    private void upload(int kind) {
        if (composeImg == null) { flash("เลือกรูปก่อน — ลากไฟล์มาวาง หรือถ่ายรูป"); return; }
        try {
            byte[] data = ImageUtil.toJpeg(composeImg, DatapadServer.MAX_IMAGE - 2048);
            int total = (data.length + DatapadServer.CHUNK - 1) / DatapadServer.CHUNK;
            String cap = input != null ? input.getValue() : "";
            for (int i = 0; i < total; i++) {
                int from = i * DatapadServer.CHUNK, len = Math.min(DatapadServer.CHUNK, data.length - from);
                ModMessages.sendToServer(new ImageUploadC2SPacket(kind, cap, i, total, Arrays.copyOfRange(data, from, from + len)));
            }
            setApp(App.IG);
            flash("กำลังอัปโหลด… (" + data.length / 1024 + " KB)");
        } catch (Exception e) {
            flash("แปลงรูปไม่สำเร็จ: " + e.getMessage());
        }
    }

    private void renderComments(GuiGraphics g, int mx, int my) {
        CompoundTag p = post(postId);
        if (p == null) { contentH = 0; return; }
        int y = cy - scroll + 2;
        String author = p.getString("author");
        List<FormattedCharSequence> cap = wrap(p.getString("cap").isEmpty() ? "(ไม่มีแคปชัน)" : p.getString("cap"), cw - 40);
        card(g, cx, y, cw, 22 + cap.size() * 10, false);
        gradRing(g, cx + 13, y + 13, 9, 1.2f, 0xFFFCAF45, 0xFF833AB4);
        avatar(g, cx + 5, y + 5, 16, author);
        g.drawString(font, author, cx + 28, y + 5, TEXT, false);
        int ty = y + 16;
        for (FormattedCharSequence line : cap) { g.drawString(font, line, cx + 28, ty, 0xFFC9D6E2, false); ty += 10; }
        y += 28 + cap.size() * 10;
        ListTag cm = p.getList("cm", Tag.TAG_COMPOUND);
        if (cm.isEmpty()) { empty(g, y, "ยังไม่มีความคิดเห็น", "เป็นคนแรกที่คอมเมนต์"); y += 60; }
        for (int i = 0; i < cm.size(); i++) {
            CompoundTag c = cm.getCompound(i);
            String from = c.getString("from");
            List<FormattedCharSequence> lines = wrap(c.getString("x"), cw - 40);
            avatar(g, cx + 4, y + 2, 16, from);
            int bh = 14 + lines.size() * 10;
            rrect(g, cx + 26, y, Math.min(cw - 28, maxW(lines) + 14 > font.width(from) + 50 ? maxW(lines) + 14 : font.width(from) + 50), bh, 7, CARD);
            g.drawString(font, from, cx + 32, y + 3, CYAN, false);
            text(g, font, ago(c.getLong("t")), cx + 36 + font.width(from), y + 4, DIM, 0.75f);
            int ly = y + 13;
            for (FormattedCharSequence l : lines) { g.drawString(font, l, cx + 32, ly, TEXT, false); ly += 10; }
            y += bh + 6;
        }
        endContent(y);
    }

    private int maxW(List<FormattedCharSequence> lines) {
        int w = 0;
        for (FormattedCharSequence l : lines) w = Math.max(w, font.width(l));
        return w;
    }

    // ---------- โทรศัพท์ ----------
    private void renderPhone(GuiGraphics g, int mx, int my) {
        if (DatapadClient.callState != CallManager.IDLE) { renderCall(g, mx, my); return; }
        int y = cy - scroll + 2;
        // แท็บแบบแคปซูล
        int tw = Math.min(200, cw), tx = cx + (cw - tw) / 2;
        rrect(g, tx, y, tw, 18, 9, 0x22FFFFFF);
        float slide = phoneRecent ? 1f : 0f;
        rgrad(g, tx + 2 + (int) ((tw / 2 - 2) * slide), y + 2, tw / 2 - 2, 14, 7, 0xFF5BF0A0, 0xFF16A35A);
        textC(g, font, "รายชื่อ", tx + tw / 4f, y + 5, phoneRecent ? SUB : 0xFFFFFFFF, 1f);
        textC(g, font, "ล่าสุด", tx + tw * 3 / 4f, y + 5, phoneRecent ? 0xFFFFFFFF : SUB, 1f);
        hit(tx, y, tw / 2, 18, () -> { phoneRecent = false; scroll = 0; });
        hit(tx + tw / 2, y, tw / 2, 18, () -> { phoneRecent = true; scroll = 0; });
        y += 26;
        if (!phoneRecent) {
            List<CompoundTag> cs = list("contacts");
            if (cs.isEmpty()) {
                empty(g, y, "ยังไม่มีรายชื่อ", "เพิ่มเบอร์เพื่อนในแอปรายชื่อก่อน");
                btn(g, cx + cw / 2 - 50, y + 58, 100, 18, "ไปที่รายชื่อ", S_PRIMARY, () -> setApp(App.CONTACTS), mx, my, true);
                y += 84;
            }
            for (CompoundTag c : cs) {
                String alias = c.getString("alias"), num = c.getString("num");
                boolean hov = hover(mx, my, cx, y, cw, 28);
                card(g, cx, y, cw, 28, hov);
                avatar(g, cx + 5, y + 4, 20, alias);
                if (c.getBoolean("online")) { circle(g, cx + 22, y + 21, 3.5f, 0xFF101C2C); circle(g, cx + 22, y + 21, 2.5f, GREEN); }
                g.drawString(font, fit(font, alias, cw - 80), cx + 32, y + 5, TEXT, false);
                text(g, font, num, cx + 32, y + 16, SUB, 0.8f);
                callButton(g, cx + cw - 26, y + 4, 20, () -> call(num), mx, my);
                y += 32;
            }
        } else {
            List<CompoundTag> calls = list("calls");
            if (calls.isEmpty()) { empty(g, y, "ยังไม่มีประวัติการโทร", null); y += 50; }
            for (CompoundTag c : calls) {
                boolean out = c.getBoolean("out"), missed = c.getBoolean("missed");
                String who = c.getString("who"), num = c.getString("num");
                boolean hov = hover(mx, my, cx, y, cw, 28);
                card(g, cx, y, cw, 28, hov);
                circle(g, cx + 14, y + 14, 9, alpha(missed ? RED : GREEN, 0.18f));
                textC(g, font, out ? "↗" : "↙", cx + 14.5f, y + 10, missed ? RED : GREEN, 1f);
                g.drawString(font, fit(font, who, cw - 90), cx + 30, y + 5, missed && !out ? RED : TEXT, false);
                text(g, font, (out ? "โทรออก" : missed ? "ไม่ได้รับ" : "สายเข้า") + " • " + ago(c.getLong("t")), cx + 30, y + 16, SUB, 0.8f);
                if (isContact(num)) callButton(g, cx + cw - 26, y + 4, 20, () -> call(num), mx, my);
                y += 32;
            }
        }
        endContent(y);
    }

    private void callButton(GuiGraphics g, int x, int y, int s, Runnable r, int mx, int my) {
        boolean hov = hover(mx, my, x, y, s, s);
        circle(g, x + s / 2f, y + s / 2f, s / 2f, hov ? 0xFF4BE896 : GREEN);
        handset(g, x + s / 2f, y + s / 2f, 0.6f, 0xFFFFFFFF);
        hit(x, y, s, s, r);
    }

    private void call(String num) {
        CompoundTag d = new CompoundTag();
        d.putString("num", num);
        DatapadClient.op("call", d);
    }

    private void renderCall(GuiGraphics g, int mx, int my) {
        scrollbar = null;
        long now = System.currentTimeMillis();
        int st = DatapadClient.callState;
        boolean active = st == CallManager.ACTIVE, incoming = st == CallManager.INCOMING;
        int c1 = active ? 0xFF0E5A3A : incoming ? 0xFF16306E : 0xFF14284A, c2 = 0xFF050A12;
        int top = sy + 14;
        g.fillGradient(sx + 1, top, sx + sw - 1, sy + sh - 1, c1, c2);
        // แสงออโรราเคลื่อนที่
        float t = (now % 8000) / 8000f * Mth2.TWO_PI;
        int glow = active ? GREEN : incoming ? 0xFF4F8CFF : CYAN;
        for (int i = 6; i > 0; i--) {
            circle(g, sx + sw * (0.3f + 0.12f * (float) Math.sin(t)), top + 40, 20 + i * 14, alpha(glow, 0.03f));
            circle(g, sx + sw * (0.75f + 0.1f * (float) Math.cos(t * 1.3f)), sy + sh - 30, 16 + i * 12, alpha(0xFF9C7BFF, 0.025f));
        }
        int mid = sx + sw / 2;
        // หัว
        text(g, font, "CELESTIX CALL", sx + 10, top + 6, alpha(TEXT, 0.7f), 0.7f);
        text(g, font, "ผ่าน Plasmo Voice", sx + sw - 10 - font.width("ผ่าน Plasmo Voice") * 0.7f, top + 6, alpha(TEXT, 0.55f), 0.7f);

        int ay = top + 22, ar = 28;
        int acx = mid, acy = ay + ar;
        if (active) {
            // วงคลื่นเสียงรอบรูป
            int bars = 40;
            for (int i = 0; i < bars; i++) {
                double a = i * Math.PI * 2 / bars;
                float amp = DatapadClient.callMuted ? 0.15f : (float) (0.35 + 0.65 * Math.abs(Math.sin(now / 140.0 + i * 0.7) * Math.sin(now / 330.0 + i * 0.31)));
                float r0 = ar + 4, r1 = ar + 5 + amp * 9;
                for (float rr = r0; rr < r1; rr += 1f)
                    g.fill(Math.round(acx + (float) Math.cos(a) * rr), Math.round(acy + (float) Math.sin(a) * rr),
                            Math.round(acx + (float) Math.cos(a) * rr) + 1, Math.round(acy + (float) Math.sin(a) * rr) + 1, alpha(GREEN, 0.85f - (rr - r0) / 14f));
            }
        } else {
            for (int k = 0; k < 3; k++) {
                float p = ((now + k * 450) % 1350) / 1350f;
                ring(g, acx, acy, ar + 3 + p * 20, 1.5f, alpha(glow, (1 - p) * 0.8f));
            }
        }
        ring(g, acx, acy, ar + 2, 1.5f, alpha(0xFFFFFFFF, 0.5f));
        avatar(g, acx - ar, acy - ar, ar * 2, DatapadClient.callName.isEmpty() ? "?" : DatapadClient.callName);

        int ty = acy + ar + 10;
        textC(g, font, fit(font, DatapadClient.callName, (int) (sw / 1.8f)), mid, ty, TEXT, 1.8f);
        textC(g, font, DatapadClient.callNumber, mid, ty + 18, SUB, 0.85f);
        String status = switch (st) {
            case CallManager.INCOMING -> "สายเรียกเข้า…";
            case CallManager.OUTGOING -> "กำลังโทร" + ".".repeat((int) (now / 400 % 4));
            default -> duration(now - DatapadClient.callStart);
        };
        if (active) {
            int pw = font.width(status) + 26;
            rrect(g, mid - pw / 2, ty + 29, pw, 14, 7, 0x3317E07A);
            circle(g, mid - pw / 2f + 8, ty + 36, 2.5f, now / 500 % 2 == 0 ? GREEN : alpha(GREEN, 0.4f));
            g.drawString(font, status, mid - pw / 2 + 14, ty + 32, GREEN, false);
        } else textC(g, font, status, mid, ty + 32, ICE, 1f);

        int by = sy + sh - 34;
        if (incoming) {
            float bob = (float) Math.abs(Math.sin(now / 250.0)) * 3;
            callCircle(g, mid - 60, by, 16, RED, false, "ปฏิเสธ", () -> DatapadClient.op("call_end"), mx, my, 0);
            callCircle(g, mid + 60, by - (int) bob, 16, GREEN, true, "รับสาย", () -> DatapadClient.op("call_accept"), mx, my, 0);
        } else if (active) {
            boolean mu = DatapadClient.callMuted;
            smallCircle(g, mid - 78, by - 2, mu ? "ไมค์ปิด" : "ปิดไมค์", mu, () -> DatapadClient.op("call_mute"), mx, my, 0);
            smallCircle(g, mid - 38, by - 2, "ข้อความ", false, () -> {
                String num = DatapadClient.callNumber;
                if (isContact(num)) { convId = null; dmNum = num; dmTitle = DatapadClient.callName; setApp(App.CHAT); onState(); }
                else flash("ยังไม่ได้เมมเบอร์นี้");
            }, mx, my, 1);
            smallCircle(g, mid + 38, by - 2, "ระดับเสียง", false, () -> flash("ปรับเสียงสาย: กด V → ระดับเสียง → โทรศัพท์"), mx, my, 2);
            smallCircle(g, mid + 78, by - 2, "ย่อ", false, () -> setApp(App.HOME), mx, my, 3);
            callCircle(g, mid, by, 16, RED, false, "วางสาย", () -> DatapadClient.op("call_end"), mx, my, 0);
        } else {
            callCircle(g, mid, by, 16, RED, false, "ยกเลิก", () -> DatapadClient.op("call_end"), mx, my, 0);
        }
        contentH = ch;
    }

    private static final class Mth2 { static final float TWO_PI = (float) (Math.PI * 2); }

    private void callCircle(GuiGraphics g, int cxp, int cyp, int r, int col, boolean accept, String label, Runnable run, int mx, int my, int unused) {
        boolean hov = Math.hypot(mx - cxp, my - cyp) <= r;
        circle(g, cxp, cyp, r + 4, alpha(col, hov ? 0.35f : 0.18f));
        circle(g, cxp, cyp, r + (hov ? 1 : 0), hov ? lighten(col) : col);
        if (accept) handset(g, cxp, cyp, 0.95f, 0xFFFFFFFF);
        else {
            g.pose().pushPose();
            g.pose().translate(cxp, cyp, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(135));
            handset(g, 0, 0, 0.95f, 0xFFFFFFFF);
            g.pose().popPose();
        }
        textC(g, font, label, cxp, cyp + r + 6, TEXT, 0.8f);
        hits.add(new Hit(cxp - r - 3, cyp - r - 3, r * 2 + 6, r * 2 + 6, false, run));
    }

    /** ปุ่มกลมเล็กในสาย: 0 ไมค์, 1 ข้อความ, 2 เสียง, 3 ย่อ */
    private void smallCircle(GuiGraphics g, int cxp, int cyp, String label, boolean on, Runnable run, int mx, int my, int icon) {
        int r = 11;
        boolean hov = Math.hypot(mx - cxp, my - cyp) <= r;
        circle(g, cxp, cyp, r, on ? 0xEEFFFFFF : alpha(0xFFFFFFFF, hov ? 0.28f : 0.14f));
        int ic = on ? 0xFF0B1628 : 0xFFFFFFFF;
        switch (icon) {
            case 0 -> { // ไมค์
                rrect(g, cxp - 2, cyp - 6, 5, 8, 2, ic);
                g.fill(cxp - 4, cyp, cxp - 3, cyp + 2, ic); g.fill(cxp + 3, cyp, cxp + 4, cyp + 2, ic);
                g.fill(cxp - 3, cyp + 2, cxp + 4, cyp + 3, ic); g.fill(cxp, cyp + 3, cxp + 1, cyp + 5, ic);
                if (on) for (int k = -6; k <= 6; k++) g.fill(cxp + k, cyp + k, cxp + k + 1, cyp + k + 1, 0xFFFF5470);
            }
            case 1 -> { rrect(g, cxp - 5, cyp - 4, 11, 7, 3, ic); g.fill(cxp - 3, cyp + 3, cxp - 1, cyp + 5, ic); }
            case 2 -> {
                g.fill(cxp - 5, cyp - 2, cxp - 2, cyp + 3, ic);
                for (int k = 0; k < 4; k++) g.fill(cxp - 2 + k, cyp - 2 - k, cxp - 1 + k, cyp + 3 + k, ic);
                ring(g, cxp + 1, cyp + 0.5f, 6, 1, alpha(ic, 0.8f));
            }
            default -> { g.fill(cxp - 4, cyp + 2, cxp + 5, cyp + 4, ic); g.fill(cxp - 4, cyp - 4, cxp + 5, cyp - 2, alpha(ic, 0.5f)); }
        }
        textC(g, font, label, cxp, cyp + r + 4, alpha(TEXT, 0.85f), 0.7f);
        hits.add(new Hit(cxp - r, cyp - r, r * 2, r * 2, false, run));
    }

    // ---------- แชท ----------
    private void renderChats(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        btn(g, cx + cw - 96, y, 94, 16, "+ กลุ่มใหม่", S_PRIMARY, () -> { groupPick.clear(); setApp(App.GROUP_NEW); }, mx, my, true);
        text(g, font, list("convs").size() + " บทสนทนา", cx + 2, y + 4, SUB, 0.85f);
        y += 22;
        List<CompoundTag> convs = list("convs");
        if (convs.isEmpty()) { empty(g, y, "ยังไม่มีข้อความ", "เริ่มแชทจากแอปรายชื่อ หรือสร้างกลุ่ม"); y += 60; }
        for (CompoundTag c : convs) {
            String title = c.getString("title"), id = c.getString("id");
            boolean grp = c.getBoolean("g");
            boolean hov = hover(mx, my, cx, y, cw, 30);
            card(g, cx, y, cw, 30, hov);
            avatar(g, cx + 5, y + 4, 22, title);
            if (grp) { circle(g, cx + 24, y + 23, 4.5f, 0xFF101C2C); circle(g, cx + 24, y + 23, 3.5f, VIOLET); }
            ListTag msgs = c.getList("msgs", Tag.TAG_COMPOUND);
            String t = "";
            String prev = "";
            if (!msgs.isEmpty()) {
                CompoundTag last = msgs.getCompound(msgs.size() - 1);
                prev = (last.getBoolean("mine") ? "คุณ: " : grp ? last.getString("from") + ": " : "") + last.getString("x");
                t = ago(last.getLong("t"));
            }
            String head = grp ? title + "  · " + c.getList("mem", Tag.TAG_STRING).size() + " คน" : title;
            g.drawString(font, fit(font, head, cw - 70), cx + 34, y + 5, TEXT, false);
            text(g, font, fit(font, prev, (int) ((cw - 50) / 0.85f)), cx + 34, y + 17, SUB, 0.85f);
            text(g, font, t, cx + cw - 6 - font.width(t) * 0.75f, y + 6, DIM, 0.75f);
            hit(cx, y, cw, 30, () -> { convId = id; dmNum = null; setApp(App.CHAT); });
            y += 34;
        }
        endContent(y);
    }

    private void renderChat(GuiGraphics g, int mx, int my) {
        CompoundTag c = conv();
        int maxW = (int) (cw * 0.68f);
        List<Object[]> rows = new ArrayList<>();
        int total = 20;
        if (c != null) {
            ListTag msgs = c.getList("msgs", Tag.TAG_COMPOUND);
            boolean grp = c.getBoolean("g");
            for (int i = 0; i < msgs.size(); i++) {
                CompoundTag m = msgs.getCompound(i);
                boolean mine = m.getBoolean("mine");
                List<FormattedCharSequence> lines = wrap(m.getString("x"), maxW - 14);
                boolean name = grp && !mine;
                rows.add(new Object[]{mine, m.getString("from"), lines, name, m.getLong("t")});
                total += lines.size() * 10 + 10 + (name ? 10 : 0) + 4;
            }
        }
        contentH = total;
        int max = Math.max(0, contentH - clipH);
        if (stickBottom) scroll = max;
        int y = cy - scroll + 2;
        if (c != null) {
            String sub = c.getBoolean("g") ? "สมาชิก: " + String.join(", ", strings(c.getList("mem", Tag.TAG_STRING))) : "แชทส่วนตัว";
            text(g, font, fit(font, sub, (int) ((cw - 70) / 0.85f)), cx + 2, y + 3, SUB, 0.85f);
            String id = c.getString("id");
            btn(g, cx + cw - 58, y, 56, 14, c.getBoolean("g") ? "ออกกลุ่ม" : "ลบแชท", S_GHOST, () -> {
                CompoundTag d = new CompoundTag(); d.putString("conv", id); DatapadClient.op("group_leave", d); setApp(App.CHATS);
            }, mx, my, true);
        } else text(g, font, "เริ่มแชทใหม่ — พิมพ์ข้อความแรกด้านล่าง", cx + 2, y + 3, SUB, 0.85f);
        y += 20;
        for (Object[] r : rows) {
            boolean mine = (Boolean) r[0];
            @SuppressWarnings("unchecked") List<FormattedCharSequence> lines = (List<FormattedCharSequence>) r[2];
            boolean name = (Boolean) r[3];
            int w = Math.max(maxW(lines), name ? font.width((String) r[1]) : 0) + 14;
            int h = lines.size() * 10 + 10 + (name ? 10 : 0);
            int bx = mine ? cx + cw - w - 4 : cx + 22;
            if (!mine) avatar(g, cx + 2, y + h - 16, 16, (String) r[1]);
            if (mine) rgrad(g, bx, y, w, h, 8, lighten(0xFF2A7BFF), 0xFF2A5BFF);
            else rrect(g, bx, y, w, h, 8, 0xE01A2838);
            int ty = y + 5;
            if (name) { g.drawString(font, (String) r[1], bx + 7, ty, CYAN, false); ty += 10; }
            for (FormattedCharSequence l : lines) { g.drawString(font, l, bx + 7, ty, TEXT, false); ty += 10; }
            y += h + 4;
        }
        endContent(y);
    }

    private static List<String> strings(ListTag l) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

    private void renderGroupNew(GuiGraphics g, int mx, int my) {
        scrollbar = null;
        text(g, font, "ชื่อกลุ่ม", cx + 2, cy + 2, SUB, 0.85f);
        int y = cy + 42 - scroll;
        text(g, font, "เลือกสมาชิก  (" + groupPick.size() + ")", cx + 2, y, SUB, 0.85f);
        y += 14;
        List<CompoundTag> cs = list("contacts");
        if (cs.isEmpty()) { text(g, font, "ยังไม่มีรายชื่อ — เพิ่มเบอร์เพื่อนก่อน", cx + 2, y, RED, 0.9f); y += 14; }
        for (CompoundTag c : cs) {
            String num = c.getString("num"), alias = c.getString("alias");
            boolean on = groupPick.contains(num);
            boolean hov = hover(mx, my, cx, y, cw, 26);
            card(g, cx, y, cw, 26, hov || on);
            avatar(g, cx + 5, y + 4, 18, alias);
            g.drawString(font, alias, cx + 30, y + 4, TEXT, false);
            text(g, font, num, cx + 30, y + 15, SUB, 0.75f);
            int bx = cx + cw - 20;
            if (on) { circle(g, bx + 7, y + 13, 7, accent()); g.drawString(font, "✔", bx + 3, y + 9, 0xFFFFFFFF, false); }
            else ring(g, bx + 7, y + 13, 7, 1.5f, SUB);
            hit(cx, y, cw, 26, () -> { if (!groupPick.remove(num)) groupPick.add(num); });
            y += 30;
        }
        endContent(y);
    }

    // ---------- รายชื่อ ----------
    private void renderContacts(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        btn(g, cx + cw - 96, y, 94, 16, "+ เพิ่มรายชื่อ", S_PRIMARY, () -> { editNum = null; setApp(App.CONTACT_EDIT); }, mx, my, true);
        text(g, font, "เบอร์ฉัน  " + DatapadClient.state.getString("num"), cx + 2, y + 4, SUB, 0.85f);
        y += 22;
        List<CompoundTag> cs = list("contacts");
        if (cs.isEmpty()) { empty(g, y, "ยังไม่มีรายชื่อ", "ขอเบอร์เพื่อน (ดูได้ที่ตั้งค่าของเขา) แล้วกด + เพิ่มรายชื่อ"); y += 60; }
        for (CompoundTag c : cs) {
            String alias = c.getString("alias"), num = c.getString("num");
            boolean hov = hover(mx, my, cx, y, cw, 32);
            card(g, cx, y, cw, 32, hov);
            avatar(g, cx + 5, y + 5, 22, alias);
            if (c.getBoolean("online")) { circle(g, cx + 24, y + 24, 4, 0xFF101C2C); circle(g, cx + 24, y + 24, 3, GREEN); }
            g.drawString(font, fit(font, alias, cw - 160), cx + 34, y + 6, TEXT, false);
            text(g, font, num, cx + 34, y + 18, SUB, 0.8f);
            int bx = cx + cw - 6;
            bx -= 20; iconBtn(g, bx, y + 6, "✕", RED, () -> { CompoundTag d = new CompoundTag(); d.putString("num", num); DatapadClient.op("contact_del", d); }, mx, my);
            bx -= 24; iconBtn(g, bx, y + 6, "✎", AMBER, () -> { editNum = num; setApp(App.CONTACT_EDIT); }, mx, my);
            bx -= 24; iconBtn(g, bx, y + 6, "✉", 0xFF4F8CFF, () -> { convId = null; dmNum = num; dmTitle = alias; setApp(App.CHAT); onState(); }, mx, my);
            bx -= 24; callButton(g, bx, y + 6, 20, () -> call(num), mx, my);
            y += 36;
        }
        endContent(y);
    }

    private void iconBtn(GuiGraphics g, int x, int y, String glyph, int col, Runnable r, int mx, int my) {
        boolean hov = hover(mx, my, x, y, 20, 20);
        circle(g, x + 10, y + 10, 10, alpha(col, hov ? 0.45f : 0.2f));
        textC(g, font, glyph, x + 10.5f, y + 6, hov ? 0xFFFFFFFF : col, 1f);
        hit(x, y, 20, 20, r);
    }

    private void renderContactEdit(GuiGraphics g, int mx, int my) {
        scrollbar = null;
        int mid = cx + cw / 2;
        String preview = input2 != null && !input2.getValue().isBlank() ? input2.getValue() : "?";
        avatar(g, mid - 16, cy + 4, 32, preview);
        text(g, font, "เบอร์โทร (5 หลัก)", fieldX + 2, fieldY - 11, SUB, 0.85f);
        text(g, font, "ชื่อที่จะเมม", fieldX + 2, field2Y - 11, SUB, 0.85f);
        btn(g, mid - 50, field2Y + 28, 100, 18, "บันทึก", S_PRIMARY, this::submit, mx, my, true);
        textC(g, font, "ต้องบันทึกเบอร์ก่อนถึงจะโทรหรือแชทได้", mid, field2Y + 54, DIM, 0.8f);
        contentH = ch;
    }

    // ---------- ตั้งค่า ----------
    private void renderSettings(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        CompoundTag st = DatapadClient.state;
        // โปรไฟล์
        rgrad(g, cx, y, cw, 56, 8, 0xE0241A48, 0xE0101C2C);
        avatar(g, cx + 8, y + 8, 40, st.getString("name").isEmpty() ? "?" : st.getString("name"));
        g.drawString(font, st.getString("name"), cx + 56, y + 10, TEXT, false);
        text(g, font, "เบอร์ของฉัน — บอกเพื่อนเพื่อให้เขา add", cx + 56, y + 22, SUB, 0.75f);
        text(g, font, st.getString("num"), cx + 56, y + 32, TEXT, 1.4f);
        btn(g, cx + cw - 64, y + 30, 56, 16, "คัดลอก", S_PRIMARY, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(st.getString("num"));
            flash("คัดลอกเบอร์แล้ว");
        }, mx, my, true);
        y += 64;

        // เสียง
        y = section(g, y, "เสียง");
        y = toggleRow(g, y, "ริงโทนสายเข้า", ClientSettings.DATAPAD_RINGTONE.get(), () -> {
            ClientSettings.DATAPAD_RINGTONE.set(!ClientSettings.DATAPAD_RINGTONE.get()); ClientSettings.DATAPAD_RINGTONE.save();
        }, mx, my);
        y = toggleRow(g, y, "เสียงแจ้งเตือนข้อความ / IG", ClientSettings.DATAPAD_NOTIFY_SOUND.get(), () -> {
            ClientSettings.DATAPAD_NOTIFY_SOUND.set(!ClientSettings.DATAPAD_NOTIFY_SOUND.get()); ClientSettings.DATAPAD_NOTIFY_SOUND.save();
        }, mx, my);

        // การโทร
        y = section(g, y + 4, "การโทร (Plasmo Voice)");
        String end = KeyBindings.CALL_END_KEY.getTranslatedKeyMessage().getString();
        String[][] info = {
                {"ปรับดัง / เบา", "V → ระดับเสียง → โทรศัพท์"},
                {"พูดในสาย", "ปุ่มพูดปกติ (คนข้างๆ ได้ยินด้วย)"},
                {"คุยลับ", "ตั้งปุ่ม \"โทรศัพท์ (ส่วนตัว)\""},
                {"สายเข้า", "รับที่ Datapad  •  วาง [" + end + "]"}};
        card(g, cx, y, cw, info.length * 14 + 6, false);
        for (int i = 0; i < info.length; i++) {
            g.drawString(font, info[i][0], cx + 8, y + 5 + i * 14, TEXT, false);
            String v = info[i][1];
            text(g, font, v, cx + cw - 8 - font.width(v) * 0.85f, y + 6 + i * 14, SUB, 0.85f);
            if (i > 0) g.fill(cx + 8, y + 2 + i * 14, cx + cw - 8, y + 3 + i * 14, 0x14FFFFFF);
        }
        y += info.length * 14 + 12;

        // เกี่ยวกับ / เครดิต
        y = section(g, y, "เกี่ยวกับ");
        int lw = Math.min(cw - 24, 200), lh = lw * 108 / 256;
        int ch2 = lh + 62;
        rgrad(g, cx, y, cw, ch2, 8, 0xE0102238, 0xE0081220);
        float pulse = 0.85f + 0.15f * (float) Math.sin((System.currentTimeMillis() % 4000) / 4000f * 6.283f);
        logo(g, cx + (cw - lw) / 2, y + 6, lw, pulse);
        int ty = y + lh + 10;
        textC(g, font, "Credit: Celestix Project", cx + cw / 2f, ty, CYAN, 0.9f);
        textC(g, font, "Datapad • " + OS_VERSION, cx + cw / 2f, ty + 12, SUB, 0.85f);
        textC(g, font, "Isekai Status Mod", cx + cw / 2f, ty + 23, SUB, 0.85f);
        textC(g, font, "© Celestix Project — All rights reserved", cx + cw / 2f, ty + 35, DIM, 0.75f);
        y += ch2 + 6;
        endContent(y);
    }

    private int section(GuiGraphics g, int y, String label) {
        text(g, font, label.toUpperCase(Locale.ROOT), cx + 4, y + 2, accent(), 0.85f);
        return y + 13;
    }

    private int toggleRow(GuiGraphics g, int y, String label, boolean on, Runnable r, int mx, int my) {
        boolean hov = hover(mx, my, cx, y, cw, 22);
        card(g, cx, y, cw, 22, hov);
        g.drawString(font, label, cx + 8, y + 7, TEXT, false);
        int tx = cx + cw - 32, ty = y + 5;
        rrect(g, tx, ty, 24, 12, 6, on ? accent() : 0xFF2A3644);
        circle(g, on ? tx + 18 : tx + 6, ty + 6, 5, 0xFFFFFFFF);
        hit(cx, y, cw, 22, r);
        return y + 25;
    }

    // ---------- ส่งข้อมูล ----------
    private void submit() {
        switch (app) {
            case CHAT -> {
                String t = input.getValue().trim();
                if (t.isEmpty()) return;
                CompoundTag d = new CompoundTag();
                d.putString("x", t);
                CompoundTag c = conv();
                if (c != null) { d.putString("conv", c.getString("id")); DatapadClient.op("msg_send", d); }
                else if (dmNum != null) { d.putString("num", dmNum); DatapadClient.op("dm_send", d); }
                input.setValue("");
                stickBottom = true;
            }
            case COMMENTS -> {
                String t = input.getValue().trim();
                if (t.isEmpty()) return;
                CompoundTag d = new CompoundTag();
                d.putInt("id", postId);
                d.putString("x", t);
                DatapadClient.op("post_comment", d);
                input.setValue("");
            }
            case GROUP_NEW -> {
                CompoundTag d = new CompoundTag();
                d.putString("name", input.getValue().trim());
                ListTag nums = new ListTag();
                for (String n : groupPick) nums.add(StringTag.valueOf(n));
                d.put("nums", nums);
                DatapadClient.op("group_create", d);
                setApp(App.CHATS);
            }
            case CONTACT_EDIT -> {
                CompoundTag d = new CompoundTag();
                d.putString("num", input.getValue());
                d.putString("alias", input2.getValue().trim());
                DatapadClient.op("contact_add", d);
                setApp(App.CONTACTS);
            }
            default -> {}
        }
    }

    // ---------- อินพุต ----------
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
                if (h.clip() && (my < cy || my >= cy + clipH || mx < cx - 2 || mx >= cx + cw + 2)) continue;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.5f, 0.35f));
                h.run().run();
                return true;
            }
        }
        if (input != null) input.setFocused(false);
        if (input2 != null) input2.setFocused(false);
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scrollBy((int) (-delta * 22));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && input != null && (input.isFocused() || (input2 != null && input2.isFocused()))) {
            if (app != App.COMPOSE) submit();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && app != App.HOME) { back(); return true; }
        boolean typing = (input != null && input.isFocused()) || (input2 != null && input2.isFocused());
        if (!typing && minecraft != null && minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void tick() {
        if (input != null) input.tick();
        if (input2 != null) input2.tick();
        if (app == App.STORY && System.currentTimeMillis() - storyStart > 5000) nextStory();
    }
}
