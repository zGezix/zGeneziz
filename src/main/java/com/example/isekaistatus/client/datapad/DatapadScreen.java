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
import java.time.LocalTime;
import java.util.*;

/** หน้าจอ Datapad: แท็บเล็ตกระจกใส + บล็อกปุ่มด้านขวา */
public class DatapadScreen extends Screen {
    enum App { HOME, IG, COMPOSE, COMMENTS, STORY, PHONE, CHATS, CHAT, GROUP_NEW, CONTACTS, CONTACT_EDIT, SETTINGS }

    private static final int TEXT = 0xFFE4F6FF, MUTED = 0xFF7F9BB8, CYAN = 0xFF4FC3F7, ICE = 0xFFB8ECFF, RED = 0xFFFF5C6C, GREEN = 0xFF55E08A, PINK = 0xFFE1306C;
    private static final int S_PRIMARY = 0, S_GOOD = 1, S_DANGER = 2, S_GHOST = 3;
    private static final int CTRL = 88;

    private record Hit(int x, int y, int w, int h, boolean clip, Runnable run) {}
    private final List<Hit> hits = new ArrayList<>();

    private App app = App.HOME;
    private int scroll, contentH;
    private boolean stickBottom;
    private final long openedAt = System.currentTimeMillis();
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

    public DatapadScreen(@Nullable App start) {
        super(Component.literal("Datapad"));
        if (start != null) app = start;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        W = Math.min(width - 16, 520);
        H = Math.min(height - 16, 290);
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        sx = x0 + 12; sy = y0 + 12; sw = W - CTRL - 22; sh = H - 24;
        cx = sx + 6; cy = sy + 17; cw = sw - 12; ch = sh - 22;
        buildWidgets(true);
        DatapadClient.op("sync");
    }

    // ---------- เปลี่ยนหน้า ----------
    private void setApp(App a) {
        if (app == App.COMPOSE && a != App.COMPOSE) { ImageCache.clearPreview(); composeTex = null; composeImg = null; }
        app = a;
        scroll = 0;
        stickBottom = a == App.CHAT;
        if (minecraft != null) buildWidgets(false);
    }

    private void back() {
        switch (app) {
            case COMPOSE, COMMENTS, STORY -> setApp(App.IG);
            case CHAT, GROUP_NEW -> setApp(App.CHATS);
            case CONTACT_EDIT -> setApp(App.CONTACTS);
            case HOME -> onClose();
            default -> setApp(App.HOME);
        }
    }

    private EditBox field(int x, int y, int w, int max, String hint, String keep) {
        EditBox e = new EditBox(font, x + 4, y + 4, w - 8, 10, Component.literal(hint));
        e.setBordered(false);
        e.setMaxLength(max);
        e.setHint(Component.literal(hint).withStyle(s -> s.withColor(0x5F7A94)));
        e.setTextColor(TEXT);
        e.setValue(keep);
        addRenderableWidget(e);
        return e;
    }

    private void buildWidgets(boolean keep) {
        String k1 = keep && input != null ? input.getValue() : "", k2 = keep && input2 != null ? input2.getValue() : "";
        clearWidgets();
        input = input2 = null;
        clipH = ch;
        switch (app) {
            case COMMENTS, CHAT -> {
                clipH = ch - 22;
                fieldX = cx; fieldY = cy + ch - 17; fieldW = cw - 48;
                input = field(fieldX, fieldY, fieldW, app == App.CHAT ? 300 : 200, app == App.CHAT ? "พิมพ์ข้อความ…" : "เขียนความเห็น…", k1);
                setInitialFocus(input);
            }
            case COMPOSE -> {
                fieldX = cx; fieldY = cy + ch - 38; fieldW = cw;
                input = field(fieldX, fieldY, fieldW, 200, "เขียนแคปชัน…", k1);
            }
            case GROUP_NEW -> {
                clipH = ch - 22;
                fieldX = cx; fieldY = cy + 12; fieldW = cw;
                input = field(fieldX, fieldY, fieldW, 32, "ชื่อกลุ่ม", k1);
            }
            case CONTACT_EDIT -> {
                fieldX = cx; fieldY = cy + 22; fieldW = Math.min(cw, 220); field2Y = cy + 56;
                input = field(fieldX, fieldY, fieldW, 12, "08x-xxx-xxxx", editNum != null && k1.isEmpty() ? editNum : k1);
                input.setFilter(s -> s.matches("[0-9\\- ]*"));
                if (editNum != null) input.setEditable(false);
                String alias = k2;
                if (editNum != null && alias.isEmpty())
                    for (CompoundTag c : list("contacts")) if (c.getString("num").equals(editNum)) alias = c.getString("alias");
                input2 = field(fieldX, field2Y, fieldW, 32, "ชื่อที่จะเมม", alias);
                setInitialFocus(editNum == null ? input : input2);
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
    }

    void flash(String msg) { flashMsg = msg; flashAt = System.currentTimeMillis(); }

    public void openCompose(@Nullable BufferedImage img) {
        if (app == App.COMPOSE) ImageCache.clearPreview();
        app = App.COMPOSE;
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

    // ---------- วาด ----------
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        hits.clear();
        g.fill(0, 0, width, height, 0x88000000);
        drawBody(g, mx, my);
        drawStatusBar(g, mx, my);

        g.enableScissor(cx, cy, cx + cw, cy + clipH);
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
        }
        g.disableScissor();
        drawFooter(g, mx, my);

        // ฟิลด์พิมพ์
        if (input != null) fieldBg(g, fieldX, fieldY, fieldW, input.isFocused());
        if (input2 != null) fieldBg(g, fieldX, field2Y, fieldW, input2.isFocused());
        super.render(g, mx, my, pt);

        // แถบสายระหว่างอยู่หน้าอื่น
        if (DatapadClient.callState != CallManager.IDLE && app != App.PHONE) {
            int bw = 150, bx = sx + sw / 2 - bw / 2, by = sy + 3;
            g.fill(bx, by, bx + bw, by + 11, 0xFF1E6B3E);
            String s = DatapadClient.callState == CallManager.ACTIVE ? "● " + DatapadClient.callName + "  " + duration(System.currentTimeMillis() - DatapadClient.callStart) : "สาย: " + DatapadClient.callName;
            g.drawCenteredString(font, s, bx + bw / 2, by + 2, TEXT);
            hits.add(new Hit(bx, by, bw, 11, false, () -> setApp(App.PHONE)));
        }
        // ข้อความแจ้ง
        if (flashMsg != null) {
            long age = System.currentTimeMillis() - flashAt;
            if (age > 3500) flashMsg = null;
            else {
                int a = age > 2900 ? (int) (255 * (3500 - age) / 600f) : 255;
                int w = font.width(flashMsg) + 16, fx = sx + sw / 2 - w / 2, fy = sy + sh - 30;
                g.fill(fx, fy, fx + w, fy + 15, (Math.max(8, a * 230 / 255) << 24) | 0x0B1622);
                g.fill(fx, fy + 14, fx + w, fy + 15, (Math.max(8, a) << 24) | 0x4FC3F7);
                g.drawCenteredString(font, flashMsg, fx + w / 2, fy + 4, (Math.max(8, a) << 24) | 0xE4F6FF);
            }
        }
    }

    private void fieldBg(GuiGraphics g, int x, int y, int w, boolean focus) {
        g.fill(x, y, x + w, y + 17, 0xFF0D1A26);
        g.fill(x, y + 16, x + w, y + 17, focus ? CYAN : 0x664FC3F7);
    }

    private void drawBody(GuiGraphics g, int mx, int my) {
        float boot = Math.min(1f, (System.currentTimeMillis() - openedAt) / 450f);
        int gx1 = x0 + W - CTRL + 4;
        // เงา
        g.fill(x0 + 5, y0 + 7, x0 + W + 5, y0 + H + 7, 0x66000000);
        // แผ่นกระจกใส (ขอบบน/ล่างงอขึ้น)
        g.fill(x0, y0 + 4, gx1, y0 + H - 4, 0xB80D161F);
        g.fillGradient(x0 + 2, y0, gx1, y0 + 6, 0xAA9FB4C8, 0x33405870);
        g.fillGradient(x0 + 2, y0 + H - 6, gx1, y0 + H, 0x33405870, 0xAA9FB4C8);
        g.fill(x0, y0 + 4, x0 + 1, y0 + H - 4, 0x88B8ECFF);
        // แสงสะท้อนเฉียงบนกระจก
        for (int i = 0; i < H - 8; i += 2) {
            int off = (int) (i * 0.55f);
            int xa = x0 + 60 + off, xb = Math.min(gx1 - 2, xa + 46);
            if (xa < gx1 - 2) g.fill(xa, y0 + 4 + i, xb, y0 + 6 + i, 0x08FFFFFF);
        }
        // บล็อกควบคุมด้านขวา
        int bx = x0 + W - CTRL;
        g.fill(bx, y0 + 2, x0 + W, y0 + H - 2, 0xFF1C2128);
        g.fill(bx, y0 + 2, x0 + W, y0 + 3, 0xFF3A424D);
        g.fill(bx, y0 + H - 3, x0 + W, y0 + H - 2, 0xFF0C0F13);
        g.fill(bx, y0 + 2, bx + 1, y0 + H - 2, 0xFF2D343D);
        g.fill(x0 + W - 1, y0 + 2, x0 + W, y0 + H - 2, 0xFF0C0F13);
        // ปุ่ม Fn / SET
        int by = y0 + 16;
        hwButton(g, bx + 9, by, 32, 20, "Fn", mx, my, () -> setApp(App.HOME));
        hwButton(g, bx + 47, by, 32, 20, "SET", mx, my, () -> setApp(App.SETTINGS));
        // D-pad
        int dcx = bx + CTRL / 2, dcy = y0 + H / 2 - 2, r = 24;
        for (int dy = -r; dy <= r; dy++) {
            int hw = r - Math.abs(dy);
            g.fill(dcx - hw, dcy + dy, dcx + hw + 1, dcy + dy + 1, 0xFF2A313A);
        }
        for (int dy = -r + 3; dy <= r - 3; dy++) {
            int hw = r - 3 - Math.abs(dy);
            g.fill(dcx - hw, dcy + dy, dcx + hw + 1, dcy + dy + 1, 0xFF232931);
        }
        g.fill(dcx - 13, dcy, dcx + 14, dcy + 1, 0xCCE4F6FF);
        g.fill(dcx, dcy - 13, dcx + 1, dcy + 14, 0xCCE4F6FF);
        hits.add(new Hit(dcx - 8, dcy - r, 17, 14, false, () -> scrollBy(-40)));
        hits.add(new Hit(dcx - 8, dcy + r - 13, 17, 14, false, () -> scrollBy(40)));
        hits.add(new Hit(dcx - r, dcy - 8, 14, 17, false, this::back));
        hits.add(new Hit(dcx + r - 13, dcy - 8, 14, 17, false, () -> { if (app == App.STORY) nextStory(); }));
        // ไฟสถานะ
        boolean alert = DatapadClient.callState != CallManager.IDLE || !DatapadClient.TOASTS.isEmpty();
        float blink = alert ? (System.currentTimeMillis() / 300 % 2 == 0 ? 1f : 0.3f) : 0.6f;
        g.fill(x0 + W - 22, y0 + H - 70, x0 + W - 12, y0 + H - 62, ((int) (255 * blink) << 24) | 0x4FC3F7);
        g.drawString(font, "D4", x0 + W - 24, y0 + H - 58, 0xFF4FC3F7, false);
        // ลำโพง
        for (int i = 0; i < 6; i++) for (int j = 0; j < 4; j++)
            g.fill(bx + 10 + i * 4, y0 + H - 44 + j * 4, bx + 12 + i * 4, y0 + H - 42 + j * 4, 0xFF0A0C0F);
        // โลโก้
        g.pose().pushPose();
        g.pose().translate(bx + 44, y0 + H - 30, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(font, "ISEKAI", 0, 0, 0xFFE4F6FF, false);
        g.drawString(font, "DATAPAD", 0, 10, 0xFF4FC3F7, false);
        g.pose().popPose();
        // พอร์ต
        g.fill(bx - 30, y0 + H - 2, bx - 6, y0 + H, 0xFF2A2F36);
        g.fill(bx + 20, y0 + H - 2, bx + 34, y0 + H, 0xFF0A0C0F);

        // จอแสดงผล
        g.fill(sx, sy, sx + sw, sy + sh, 0xF007101A);
        for (int gx = sx + 16; gx < sx + sw; gx += 16) g.fill(gx, sy, gx + 1, sy + sh, 0x0C4FC3F7);
        for (int gy = sy + 16; gy < sy + sh; gy += 16) g.fill(sx, gy, sx + sw, gy + 1, 0x0C4FC3F7);
        g.fill(sx, sy, sx + sw, sy + 1, 0x884FC3F7);
        g.fill(sx, sy + sh - 1, sx + sw, sy + sh, 0x554FC3F7);
        g.fill(sx, sy, sx + 1, sy + sh, 0x554FC3F7);
        g.fill(sx + sw - 1, sy, sx + sw, sy + sh, 0x554FC3F7);
        if (boot < 1f) {
            int ly = sy + (int) (sh * boot);
            g.fill(sx, ly, sx + sw, ly + 2, 0xAA9BE7FF);
            g.fill(sx, ly, sx + sw, sy + sh, 0xC007101A);
        }
    }

    private void hwButton(GuiGraphics g, int x, int y, int w, int h, String label, int mx, int my, Runnable r) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF323B46 : 0xFF262C34);
        g.fill(x, y, x + w, y + 1, 0xFF404955);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF101317);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, 0xFFDDE6EE);
        hits.add(new Hit(x, y, w, h, false, r));
    }

    private String title() {
        return switch (app) {
            case HOME -> "";
            case IG -> "IG";
            case COMPOSE -> "โพสต์ใหม่";
            case COMMENTS -> "ความคิดเห็น";
            case STORY -> "สตอรี่";
            case PHONE -> "โทรศัพท์";
            case CHATS -> "แชท";
            case CHAT -> { CompoundTag c = conv(); yield c != null ? c.getString("title") : dmTitle; }
            case GROUP_NEW -> "สร้างกลุ่ม";
            case CONTACTS -> "รายชื่อ";
            case CONTACT_EDIT -> editNum == null ? "เพิ่มเบอร์" : "แก้ชื่อ";
            case SETTINGS -> "ตั้งค่า";
        };
    }

    private void drawStatusBar(GuiGraphics g, int mx, int my) {
        int y = sy + 4;
        int x = sx + 6;
        if (app != App.HOME) {
            boolean hov = mx >= x - 2 && mx < x + 12 && my >= y - 2 && my < y + 10;
            g.drawString(font, "‹", x, y, hov ? ICE : CYAN, false);
            hits.add(new Hit(x - 3, y - 3, 16, 14, false, this::back));
            x += 12;
        }
        String t = title();
        if (t.length() > 26) t = t.substring(0, 25) + "…";
        g.drawString(font, t, x, y, TEXT, false);
        LocalTime now = LocalTime.now();
        String clock = String.format("%02d:%02d", now.getHour(), now.getMinute());
        int rx = sx + sw - 6 - font.width(clock);
        g.drawString(font, clock, rx, y, ICE, false);
        for (int i = 0; i < 4; i++) g.fill(rx - 18 + i * 3, y + 7 - i * 2, rx - 16 + i * 3, y + 8, i < 3 ? CYAN : 0x664FC3F7);
        g.fill(sx + 4, sy + 14, sx + sw - 4, sy + 15, 0x334FC3F7);
    }

    private void drawFooter(GuiGraphics g, int mx, int my) {
        if (app == App.COMMENTS || app == App.CHAT) {
            g.fill(cx, cy + clipH, cx + cw, cy + clipH + 1, 0x334FC3F7);
            btn(g, cx + cw - 44, fieldY, 44, 17, "ส่ง", S_PRIMARY, this::submit, mx, my, false);
        } else if (app == App.GROUP_NEW) {
            btn(g, cx + cw - 90, cy + ch - 18, 90, 17, "สร้างกลุ่ม", S_PRIMARY, this::submit, mx, my, false);
        }
    }

    // ---------- ตัวช่วยวาด ----------
    private void btn(GuiGraphics g, int x, int y, int w, int h, String label, int style, Runnable r, int mx, int my, boolean clip) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h && (!clip || (my >= cy && my < cy + clipH));
        int fill, edge;
        switch (style) {
            case S_GOOD -> { fill = 0xFF1C5E38; edge = GREEN; }
            case S_DANGER -> { fill = 0xFF5E1B25; edge = RED; }
            case S_GHOST -> { fill = 0x22101C28; edge = 0x884FC3F7; }
            default -> { fill = 0xFF15506E; edge = CYAN; }
        }
        if (hov) fill = lighten(fill);
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y + h - 1, x + w, y + h, edge);
        g.fill(x, y, x + 1, y + h, (edge & 0x00FFFFFF) | 0x66000000);
        String l = label;
        while (font.width(l) > w - 4 && l.length() > 1) l = l.substring(0, l.length() - 1);
        g.drawCenteredString(font, l, x + w / 2, y + (h - 8) / 2, TEXT);
        hits.add(new Hit(x, y, w, h, clip, r));
    }

    private static int lighten(int c) {
        int a = c >>> 24, r = Math.min(255, ((c >> 16) & 255) + 28), gg = Math.min(255, ((c >> 8) & 255) + 28), b = Math.min(255, (c & 255) + 28);
        return (Math.max(a, 0x55) << 24) | (r << 16) | (gg << 8) | b;
    }

    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, true, r)); }

    private static final int[] AVATAR = {0xFF4FC3F7, 0xFFE1306C, 0xFF55E08A, 0xFFFFB74D, 0xFFB388FF, 0xFFFF7043, 0xFF26C6DA, 0xFFF06292};

    private void avatar(GuiGraphics g, int x, int y, int size, String name, int ring) {
        int col = AVATAR[Math.floorMod(name.hashCode(), AVATAR.length)];
        float r = size / 2f;
        if (ring != 0) circle(g, x + r, y + r, r + 1.5f, ring);
        circle(g, x + r, y + r, r, col);
        String ini = name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        g.drawCenteredString(font, ini, x + size / 2, y + size / 2 - 4, 0xFFFFFFFF);
    }

    private static void circle(GuiGraphics g, float cxp, float cyp, float r, int col) {
        for (int dy = (int) -r; dy <= r; dy++) {
            int hw = (int) Math.sqrt(Math.max(0, r * r - dy * dy));
            g.fill((int) cxp - hw, (int) cyp + dy, (int) cxp + hw, (int) cyp + dy + 1, col);
        }
    }

    private void image(GuiGraphics g, ImageCache.Img img, int x, int y, int w, int h) {
        g.blit(img.id(), x, y, w, h, 0, 0, img.w(), img.h(), img.w(), img.h());
    }

    /** วางรูปให้พอดีกรอบ (คงสัดส่วน) */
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
            int barY = cy + (clipH - barH) * scroll / max;
            g_scrollbar = new int[]{cx + cw - 2, barY, barH};
        } else g_scrollbar = null;
    }
    private int[] g_scrollbar;

    private void drawScrollbar(GuiGraphics g) {
        if (g_scrollbar != null) g.fill(g_scrollbar[0], g_scrollbar[1], g_scrollbar[0] + 2, g_scrollbar[1] + g_scrollbar[2], 0x884FC3F7);
    }

    // ---------- HOME ----------
    private void renderHome(GuiGraphics g, int mx, int my) {
        CompoundTag st = DatapadClient.state;
        LocalTime now = LocalTime.now();
        g.pose().pushPose();
        g.pose().translate(cx + 4, cy + 8, 0);
        g.pose().scale(3f, 3f, 1f);
        g.drawString(font, String.format("%02d:%02d", now.getHour(), now.getMinute()), 0, 0, TEXT, false);
        g.pose().popPose();
        g.drawString(font, st.getString("name"), cx + 6, cy + 42, ICE, false);
        g.drawString(font, st.getString("num").isEmpty() ? "กำลังเชื่อมต่อ…" : "เบอร์ " + st.getString("num"), cx + 6, cy + 54, MUTED, false);
        long missed = list("calls").stream().filter(c -> c.getBoolean("missed") && !c.getBoolean("out")
                && DatapadClient.now() - c.getLong("t") < 3600_000L).count();
        if (missed > 0) g.drawString(font, "สายที่ไม่ได้รับ " + missed, cx + 6, cy + 68, RED, false);

        String[] names = {"IG", "โทร", "แชท", "รายชื่อ", "กล้อง", "ตั้งค่า"};
        App[] targets = {App.IG, App.PHONE, App.CHATS, App.CONTACTS, null, App.SETTINGS};
        int tile = 40, gap = 14;
        int gridW = 3 * tile + 2 * gap;
        int gx = cx + cw - gridW - 4, gy = cy + Math.max(4, (ch - (2 * tile + gap + 20)) / 2);
        for (int i = 0; i < 6; i++) {
            int tx = gx + (i % 3) * (tile + gap), ty = gy + (i / 3) * (tile + gap + 8);
            boolean hov = mx >= tx && mx < tx + tile && my >= ty && my < ty + tile;
            drawAppIcon(g, i, tx, ty - (hov ? 1 : 0), tile);
            g.drawCenteredString(font, names[i], tx + tile / 2, ty + tile + 3, hov ? TEXT : ICE);
            App t = targets[i];
            hit(tx, ty, tile, tile + 12, t == null ? DatapadClient::startCapture : () -> setApp(t));
        }
        if (DatapadClient.callState != CallManager.IDLE)
            btn(g, cx + 6, cy + ch - 22, 110, 16, "กลับไปที่สาย", S_GOOD, () -> setApp(App.PHONE), mx, my, true);
        endContent(cy + ch);
    }

    private void drawAppIcon(GuiGraphics g, int i, int x, int y, int s) {
        switch (i) {
            case 0 -> { // IG
                g.fillGradient(x, y, x + s, y + s, 0xFF833AB4, 0xFFFCAF45);
                g.fill(x, y + s * 2 / 3, x + s, y + s, 0x55FD1D1D);
                outline(g, x + 9, y + 9, s - 18, s - 18, 0xFFFFFFFF);
                circleOutline(g, x + s / 2f, y + s / 2f, 6, 0xFFFFFFFF);
                g.fill(x + s - 14, y + 12, x + s - 12, y + 14, 0xFFFFFFFF);
            }
            case 1 -> { // โทร
                g.fill(x, y, x + s, y + s, 0xFF23A866);
                g.fill(x + 11, y + 10, x + 17, y + 17, 0xFFFFFFFF);
                g.fill(x + 23, y + 23, x + 30, y + 29, 0xFFFFFFFF);
                for (int k = 0; k < 9; k++) g.fill(x + 13 + k, y + 16 + k, x + 17 + k, y + 19 + k, 0xFFFFFFFF);
            }
            case 2 -> { // แชท
                g.fill(x, y, x + s, y + s, 0xFF2E7BFF);
                g.fill(x + 8, y + 10, x + s - 8, y + s - 14, 0xFFFFFFFF);
                for (int k = 0; k < 5; k++) g.fill(x + 12, y + s - 14 + k, x + 17 - k, y + s - 13 + k, 0xFFFFFFFF);
                for (int k = 0; k < 3; k++) g.fill(x + 13 + k * 6, y + 16, x + 16 + k * 6, y + 19, 0xFF2E7BFF);
            }
            case 3 -> { // รายชื่อ
                g.fill(x, y, x + s, y + s, 0xFFE89A2C);
                circle(g, x + s / 2f, y + 15, 6, 0xFFFFFFFF);
                g.fill(x + 10, y + 24, x + s - 10, y + s - 8, 0xFFFFFFFF);
            }
            case 4 -> { // กล้อง
                g.fill(x, y, x + s, y + s, 0xFF4A5666);
                g.fill(x + 7, y + 13, x + s - 7, y + s - 9, 0xFF1A1F26);
                g.fill(x + 14, y + 10, x + 22, y + 13, 0xFF1A1F26);
                circle(g, x + s / 2f, y + s / 2f + 2, 7, 0xFF7FD8FF);
                circle(g, x + s / 2f, y + s / 2f + 2, 3, 0xFF0B1622);
            }
            default -> { // ตั้งค่า
                g.fill(x, y, x + s, y + s, 0xFF33414F);
                circle(g, x + s / 2f, y + s / 2f, 11, 0xFFC9D6E2);
                for (int k = 0; k < 4; k++) {
                    g.fill(x + s / 2 - 2, y + 5, x + s / 2 + 2, y + s - 5, 0xFFC9D6E2);
                    g.fill(x + 5, y + s / 2 - 2, x + s - 5, y + s / 2 + 2, 0xFFC9D6E2);
                }
                circle(g, x + s / 2f, y + s / 2f, 4, 0xFF33414F);
            }
        }
        g.fill(x, y, x + s, y + 1, 0x55FFFFFF);
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 2, c);
        g.fill(x, y + h - 2, x + w, y + h, c);
        g.fill(x, y, x + 2, y + h, c);
        g.fill(x + w - 2, y, x + w, y + h, c);
    }

    private static void circleOutline(GuiGraphics g, float cxp, float cyp, float r, int c) {
        for (int a = 0; a < 48; a++) {
            double t = a * Math.PI * 2 / 48;
            int px = (int) (cxp + Math.cos(t) * r), py = (int) (cyp + Math.sin(t) * r);
            g.fill(px - 1, py - 1, px + 1, py + 1, c);
        }
    }

    // ---------- IG ----------
    private Map<String, List<CompoundTag>> storiesByAuthor() {
        Map<String, List<CompoundTag>> m = new LinkedHashMap<>();
        for (CompoundTag s : list("stories")) m.computeIfAbsent(s.getString("aid"), k -> new ArrayList<>()).add(s);
        return m;
    }

    private void renderIg(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        g.pose().pushPose();
        g.pose().translate(cx + 2, y, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        g.drawString(font, "IG", 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
        g.fillGradient(cx + 2, y + 14, cx + 22, y + 15, 0xFF833AB4, 0xFFFCAF45);
        btn(g, cx + cw - 64, y, 62, 14, "+ โพสต์", S_PRIMARY, () -> openCompose(null), mx, my, true);
        y += 20;

        // สตอรี่
        int sxp = cx + 2;
        String myName = DatapadClient.state.getString("name");
        avatar(g, sxp, y, 26, myName, 0xFF33414F);
        g.fill(sxp + 18, y + 18, sxp + 27, y + 27, CYAN);
        g.drawCenteredString(font, "+", sxp + 23, y + 19, 0xFFFFFFFF);
        g.pose().pushPose();
        g.pose().translate(sxp + 13, y + 30, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawCenteredString(font, "สตอรี่คุณ", 0, 0, MUTED);
        g.pose().popPose();
        hit(sxp, y, 26, 36, () -> openCompose(null));
        sxp += 38;
        for (Map.Entry<String, List<CompoundTag>> e : storiesByAuthor().entrySet()) {
            if (sxp > cx + cw - 30) break;
            List<CompoundTag> st = e.getValue();
            String name = st.get(0).getString("author");
            avatar(g, sxp, y, 26, name, PINK);
            String label = name.length() > 7 ? name.substring(0, 6) + "…" : name;
            g.pose().pushPose();
            g.pose().translate(sxp + 13, y + 30, 0);
            g.pose().scale(0.75f, 0.75f, 1f);
            g.drawCenteredString(font, label, 0, 0, ICE);
            g.pose().popPose();
            hit(sxp, y, 26, 36, () -> openStories(st));
            sxp += 36;
        }
        y += 42;
        g.fill(cx, y, cx + cw, y + 1, 0x334FC3F7);
        y += 6;

        List<CompoundTag> posts = list("posts");
        if (posts.isEmpty()) {
            g.drawCenteredString(font, "ยังไม่มีโพสต์ — กด + โพสต์ เพื่อลงรูปแรก", cx + cw / 2, y + 20, MUTED);
            y += 40;
        }
        boolean op = DatapadClient.state.getBoolean("op");
        int iwMax = Math.min(cw - 8, 260);
        for (CompoundTag p : posts) {
            String author = p.getString("author");
            int id = p.getInt("id");
            avatar(g, cx + 2, y, 14, author, 0);
            g.drawString(font, author, cx + 20, y + 3, TEXT, false);
            g.drawString(font, ago(p.getLong("t")), cx + 24 + font.width(author), y + 3, MUTED, false);
            if (p.getBoolean("mine") || op)
                btn(g, cx + cw - 30, y, 28, 13, "ลบ", S_GHOST, () -> { CompoundTag d = new CompoundTag(); d.putInt("id", id); DatapadClient.op("post_del", d); }, mx, my, true);
            y += 18;
            ImageCache.Img img = ImageCache.get(p.getString("img"));
            int ih;
            int ix = cx + (cw - iwMax) / 2;
            if (img != null) {
                ih = Math.min(170, iwMax * img.h() / img.w());
                g.fill(ix, y, ix + iwMax, y + ih, 0xFF000000);
                imageFit(g, img, ix, y, iwMax, ih);
            } else {
                ih = 100;
                g.fill(ix, y, ix + iwMax, y + ih, 0xFF0D1A26);
                g.drawCenteredString(font, "กำลังโหลดรูป…", ix + iwMax / 2, y + ih / 2 - 4, MUTED);
            }
            int fy = y;
            hits.add(new Hit(ix, fy, iwMax, ih, true, () -> {
                if (System.currentTimeMillis() - lastImgClick < 350 && lastImgId == id && !p.getBoolean("liked")) like(id);
                lastImgClick = System.currentTimeMillis();
                lastImgId = id;
            }));
            y += ih + 4;
            boolean liked = p.getBoolean("liked");
            String heart = (liked ? "❤ " : "♡ ") + p.getInt("likes");
            g.drawString(font, heart, cx + 4, y, liked ? RED : TEXT, false);
            hit(cx + 2, y - 2, font.width(heart) + 6, 12, () -> like(id));
            String cm = "ความเห็น " + p.getList("cm", Tag.TAG_COMPOUND).size();
            int cmx = cx + 14 + font.width(heart);
            g.drawString(font, cm, cmx, y, ICE, false);
            hit(cmx - 2, y - 2, font.width(cm) + 6, 12, () -> { postId = id; setApp(App.COMMENTS); });
            y += 12;
            String cap = p.getString("cap");
            if (!cap.isEmpty()) {
                for (FormattedCharSequence line : wrap(author + "  " + cap, cw - 8)) {
                    g.drawString(font, line, cx + 4, y, 0xFFC9D6E2, false);
                    y += 10;
                }
            }
            y += 6;
            g.fill(cx + 20, y, cx + cw - 20, y + 1, 0x224FC3F7);
            y += 8;
        }
        endContent(y);
        drawScrollbar(g);
    }

    private long lastImgClick;
    private int lastImgId = -1;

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
        if (storyQueue.isEmpty() || storyIdx >= storyQueue.size()) { setApp(App.IG); return; }
        CompoundTag s = storyQueue.get(storyIdx);
        g.fill(cx, cy, cx + cw, cy + ch, 0xFF000000);
        ImageCache.Img img = ImageCache.get(s.getString("img"));
        if (img != null) imageFit(g, img, cx, cy + 14, cw, ch - 14);
        else g.drawCenteredString(font, "กำลังโหลด…", cx + cw / 2, cy + ch / 2, MUTED);
        float prog = Math.min(1f, (System.currentTimeMillis() - storyStart) / 5000f);
        int n = storyQueue.size(), seg = (cw - 4 - (n - 1) * 2) / n;
        for (int i = 0; i < n; i++) {
            int bx = cx + 2 + i * (seg + 2);
            g.fill(bx, cy + 2, bx + seg, cy + 4, 0x66FFFFFF);
            float f = i < storyIdx ? 1f : i == storyIdx ? prog : 0f;
            g.fill(bx, cy + 2, bx + (int) (seg * f), cy + 4, 0xFFFFFFFF);
        }
        avatar(g, cx + 4, cy + 7, 12, s.getString("author"), PINK);
        g.drawString(font, s.getString("author") + "  " + ago(s.getLong("t")), cx + 20, cy + 9, 0xFFFFFFFF, true);
        hit(cx, cy + 14, cw / 3, ch - 14, () -> { if (storyIdx > 0) { storyIdx--; storyStart = System.currentTimeMillis(); } });
        hit(cx + cw / 3, cy + 14, cw - cw / 3, ch - 14, this::nextStory);
        if (s.getBoolean("mine") || DatapadClient.state.getBoolean("op")) {
            int id = s.getInt("id");
            btn(g, cx + cw - 32, cy + 7, 30, 12, "ลบ", S_DANGER, () -> {
                CompoundTag d = new CompoundTag(); d.putInt("id", id); DatapadClient.op("story_del", d); setApp(App.IG);
            }, mx, my, true);
        }
        contentH = ch;
    }

    private void renderCompose(GuiGraphics g, int mx, int my) {
        int boxH = ch - 46;
        if (composeTex != null) {
            g.fill(cx, cy, cx + cw, cy + boxH, 0xFF000000);
            imageFit(g, composeTex, cx, cy, cw, boxH);
        } else {
            g.fill(cx, cy, cx + cw, cy + boxH, 0x22101C28);
            long t = System.currentTimeMillis() / 120;
            for (int x = cx; x < cx + cw; x += 8) {
                int c = ((x / 8 + t) % 2 == 0) ? 0xAA4FC3F7 : 0x334FC3F7;
                g.fill(x, cy, x + 4, cy + 1, c);
                g.fill(x, cy + boxH - 1, x + 4, cy + boxH, c);
            }
            for (int y = cy; y < cy + boxH; y += 8) {
                int c = ((y / 8 + t) % 2 == 0) ? 0xAA4FC3F7 : 0x334FC3F7;
                g.fill(cx, y, cx + 1, y + 4, c);
                g.fill(cx + cw - 1, y, cx + cw, y + 4, c);
            }
            g.drawCenteredString(font, "ลากไฟล์รูปจากคอมมาวางตรงนี้", cx + cw / 2, cy + boxH / 2 - 22, TEXT);
            g.drawCenteredString(font, "PNG • JPG • BMP • GIF", cx + cw / 2, cy + boxH / 2 - 10, MUTED);
            btn(g, cx + cw / 2 - 50, cy + boxH / 2 + 6, 100, 18, "ถ่ายรูปด้วยกล้อง", S_PRIMARY, DatapadClient::startCapture, mx, my, true);
        }
        int by = cy + ch - 17, bw = (cw - 8) / 3;
        btn(g, cx, by, bw, 17, "ถ่ายใหม่", S_GHOST, DatapadClient::startCapture, mx, my, true);
        btn(g, cx + bw + 4, by, bw, 17, "ลงสตอรี่", S_GHOST, () -> upload(1), mx, my, true);
        btn(g, cx + 2 * (bw + 4), by, bw, 17, "โพสต์", S_PRIMARY, () -> upload(0), mx, my, true);
        contentH = ch;
    }

    private void upload(int kind) {
        if (composeImg == null) { flash("เลือกรูปก่อน (ลากไฟล์มาวาง หรือถ่ายรูป)"); return; }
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
        avatar(g, cx + 2, y, 14, author, 0);
        g.drawString(font, author, cx + 20, y + 3, TEXT, false);
        y += 18;
        for (FormattedCharSequence line : wrap(p.getString("cap").isEmpty() ? "(ไม่มีแคปชัน)" : p.getString("cap"), cw - 8)) {
            g.drawString(font, line, cx + 4, y, 0xFFC9D6E2, false);
            y += 10;
        }
        y += 4;
        g.fill(cx, y, cx + cw, y + 1, 0x334FC3F7);
        y += 6;
        ListTag cm = p.getList("cm", Tag.TAG_COMPOUND);
        if (cm.isEmpty()) { g.drawString(font, "ยังไม่มีความเห็น", cx + 4, y, MUTED, false); y += 12; }
        for (int i = 0; i < cm.size(); i++) {
            CompoundTag c = cm.getCompound(i);
            String from = c.getString("from");
            avatar(g, cx + 2, y, 12, from, 0);
            g.drawString(font, from, cx + 18, y + 2, CYAN, false);
            g.drawString(font, ago(c.getLong("t")), cx + 22 + font.width(from), y + 2, MUTED, false);
            y += 13;
            for (FormattedCharSequence line : wrap(c.getString("x"), cw - 24)) {
                g.drawString(font, line, cx + 18, y, TEXT, false);
                y += 10;
            }
            y += 5;
        }
        endContent(y);
        drawScrollbar(g);
    }

    // ---------- โทรศัพท์ ----------
    private void renderPhone(GuiGraphics g, int mx, int my) {
        if (DatapadClient.callState != CallManager.IDLE) { renderCall(g, mx, my); return; }
        int y = cy - scroll + 2;
        int tw = (cw - 4) / 2;
        btn(g, cx, y, tw, 15, "รายชื่อ", phoneRecent ? S_GHOST : S_PRIMARY, () -> { phoneRecent = false; scroll = 0; }, mx, my, true);
        btn(g, cx + tw + 4, y, tw, 15, "ล่าสุด", phoneRecent ? S_PRIMARY : S_GHOST, () -> { phoneRecent = true; scroll = 0; }, mx, my, true);
        y += 22;
        if (!phoneRecent) {
            List<CompoundTag> cs = list("contacts");
            if (cs.isEmpty()) {
                g.drawCenteredString(font, "ยังไม่มีรายชื่อ — เพิ่มเบอร์ในแอปรายชื่อก่อน", cx + cw / 2, y + 10, MUTED);
                btn(g, cx + cw / 2 - 45, y + 26, 90, 16, "ไปที่รายชื่อ", S_PRIMARY, () -> setApp(App.CONTACTS), mx, my, true);
                y += 50;
            }
            for (CompoundTag c : cs) {
                String alias = c.getString("alias"), num = c.getString("num");
                avatar(g, cx + 2, y + 2, 18, alias, 0);
                g.drawString(font, alias, cx + 26, y + 2, TEXT, false);
                g.drawString(font, num, cx + 26, y + 12, MUTED, false);
                if (c.getBoolean("online")) circle(g, cx + 18, y + 18, 3, GREEN);
                btn(g, cx + cw - 46, y + 3, 44, 15, "โทร", S_GOOD, () -> call(num), mx, my, true);
                y += 26;
            }
        } else {
            List<CompoundTag> calls = list("calls");
            if (calls.isEmpty()) { g.drawCenteredString(font, "ยังไม่มีประวัติการโทร", cx + cw / 2, y + 10, MUTED); y += 30; }
            for (CompoundTag c : calls) {
                boolean out = c.getBoolean("out"), missed = c.getBoolean("missed");
                String who = c.getString("who"), num = c.getString("num");
                g.drawString(font, out ? "↗" : "↙", cx + 4, y + 6, missed ? RED : GREEN, false);
                g.drawString(font, who, cx + 18, y + 2, missed && !out ? RED : TEXT, false);
                g.drawString(font, (out ? "โทรออก" : missed ? "ไม่ได้รับ" : "สายเข้า") + " • " + ago(c.getLong("t")), cx + 18, y + 12, MUTED, false);
                if (isContact(num)) btn(g, cx + cw - 46, y + 3, 44, 15, "โทร", S_GOOD, () -> call(num), mx, my, true);
                y += 26;
            }
        }
        endContent(y);
        drawScrollbar(g);
    }

    private void call(String num) {
        CompoundTag d = new CompoundTag();
        d.putString("num", num);
        DatapadClient.op("call", d);
    }

    private void renderCall(GuiGraphics g, int mx, int my) {
        long now = System.currentTimeMillis();
        int st = DatapadClient.callState;
        int mid = cx + cw / 2, ay = cy + 14;
        float pulse = (now % 1200) / 1200f;
        if (st != CallManager.ACTIVE) circle(g, mid, ay + 22, 22 + pulse * 10, ((int) ((1 - pulse) * 120) << 24) | 0x4FC3F7);
        avatar(g, mid - 22, ay, 44, DatapadClient.callName, st == CallManager.ACTIVE ? GREEN : CYAN);
        g.pose().pushPose();
        g.pose().translate(mid, ay + 52, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        g.drawCenteredString(font, DatapadClient.callName, 0, 0, TEXT);
        g.pose().popPose();
        g.drawCenteredString(font, DatapadClient.callNumber, mid, ay + 68, MUTED);
        String status = switch (st) {
            case CallManager.INCOMING -> "สายเข้า…";
            case CallManager.OUTGOING -> "กำลังโทรออก" + ".".repeat((int) (now / 400 % 4));
            default -> "ในสาย  " + duration(now - DatapadClient.callStart);
        };
        g.drawCenteredString(font, status, mid, ay + 82, st == CallManager.ACTIVE ? GREEN : ICE);
        int by = ay + 100;
        if (st == CallManager.INCOMING) {
            btn(g, mid - 96, by, 90, 20, "รับสาย", S_GOOD, () -> DatapadClient.op("call_accept"), mx, my, true);
            btn(g, mid + 6, by, 90, 20, "ปฏิเสธ", S_DANGER, () -> DatapadClient.op("call_end"), mx, my, true);
        } else {
            btn(g, mid - 45, by, 90, 20, "วางสาย", S_DANGER, () -> DatapadClient.op("call_end"), mx, my, true);
        }
        String acc = KeyBindings.CALL_ACCEPT_KEY.getTranslatedKeyMessage().getString(), end = KeyBindings.CALL_END_KEY.getTranslatedKeyMessage().getString();
        g.drawCenteredString(font, "คีย์ลัด: รับ [" + acc + "] • วาง [" + end + "]", mid, by + 28, MUTED);
        g.drawCenteredString(font, "ปรับเสียงสาย: กด V (Plasmo) → ระดับเสียง → โทรศัพท์", mid, by + 40, MUTED);
        contentH = ch;
    }

    // ---------- แชท ----------
    private void renderChats(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        btn(g, cx + cw - 90, y, 88, 14, "+ กลุ่มใหม่", S_PRIMARY, () -> { groupPick.clear(); setApp(App.GROUP_NEW); }, mx, my, true);
        y += 20;
        List<CompoundTag> convs = list("convs");
        if (convs.isEmpty()) {
            g.drawCenteredString(font, "ยังไม่มีแชท", cx + cw / 2, y + 10, MUTED);
            g.drawCenteredString(font, "เริ่มแชทจากแอปรายชื่อ หรือสร้างกลุ่ม", cx + cw / 2, y + 22, MUTED);
            y += 40;
        }
        for (CompoundTag c : convs) {
            String title = c.getString("title"), id = c.getString("id");
            boolean grp = c.getBoolean("g");
            boolean hov = mx >= cx && mx < cx + cw && my >= y && my < y + 26 && my >= cy && my < cy + clipH;
            if (hov) g.fill(cx, y, cx + cw, y + 26, 0x224FC3F7);
            avatar(g, cx + 2, y + 3, 20, title, grp ? 0xFFB388FF : 0);
            String head = grp ? title + "  (" + c.getList("mem", Tag.TAG_STRING).size() + ")" : title;
            g.drawString(font, head, cx + 28, y + 3, TEXT, false);
            ListTag msgs = c.getList("msgs", Tag.TAG_COMPOUND);
            if (!msgs.isEmpty()) {
                CompoundTag last = msgs.getCompound(msgs.size() - 1);
                String prev = (last.getBoolean("mine") ? "คุณ: " : grp ? last.getString("from") + ": " : "") + last.getString("x");
                int maxW = cw - 40 - font.width(ago(last.getLong("t")));
                while (font.width(prev) > maxW && prev.length() > 2) prev = prev.substring(0, prev.length() - 2);
                g.drawString(font, prev, cx + 28, y + 14, MUTED, false);
                String t = ago(last.getLong("t"));
                g.drawString(font, t, cx + cw - 4 - font.width(t), y + 3, MUTED, false);
            }
            hit(cx, y, cw, 26, () -> { convId = id; dmNum = null; setApp(App.CHAT); });
            y += 28;
        }
        endContent(y);
        drawScrollbar(g);
    }

    private void renderChat(GuiGraphics g, int mx, int my) {
        CompoundTag c = conv();
        int maxW = (int) (cw * 0.68f);
        List<Object[]> rows = new ArrayList<>(); // [mine, from, lines, showName]
        int total = 18;
        if (c != null) {
            ListTag msgs = c.getList("msgs", Tag.TAG_COMPOUND);
            boolean grp = c.getBoolean("g");
            for (int i = 0; i < msgs.size(); i++) {
                CompoundTag m = msgs.getCompound(i);
                boolean mine = m.getBoolean("mine");
                List<FormattedCharSequence> lines = wrap(m.getString("x"), maxW - 10);
                boolean name = grp && !mine;
                rows.add(new Object[]{mine, m.getString("from"), lines, name});
                total += lines.size() * 10 + 8 + (name ? 10 : 0) + 4;
            }
        }
        contentH = total;
        int max = Math.max(0, contentH - clipH);
        if (stickBottom) scroll = max;
        int y = cy - scroll + 2;
        if (c != null) {
            String sub = c.getBoolean("g") ? "สมาชิก: " + String.join(", ", strings(c.getList("mem", Tag.TAG_STRING))) : "";
            if (font.width(sub) > cw - 60) { while (font.width(sub + "…") > cw - 60 && sub.length() > 3) sub = sub.substring(0, sub.length() - 1); sub += "…"; }
            g.drawString(font, sub, cx + 2, y + 2, MUTED, false);
            String id = c.getString("id");
            btn(g, cx + cw - 50, y, 48, 13, c.getBoolean("g") ? "ออกกลุ่ม" : "ลบแชท", S_GHOST, () -> {
                CompoundTag d = new CompoundTag(); d.putString("conv", id); DatapadClient.op("group_leave", d); setApp(App.CHATS);
            }, mx, my, true);
        } else {
            g.drawString(font, "เริ่มแชทใหม่ — พิมพ์ข้อความแรกด้านล่าง", cx + 2, y + 2, MUTED, false);
        }
        y += 18;
        for (Object[] r : rows) {
            boolean mine = (Boolean) r[0];
            @SuppressWarnings("unchecked") List<FormattedCharSequence> lines = (List<FormattedCharSequence>) r[2];
            boolean name = (Boolean) r[3];
            int w = 0;
            for (FormattedCharSequence l : lines) w = Math.max(w, font.width(l));
            w += 10;
            int h = lines.size() * 10 + 8 + (name ? 10 : 0);
            int bx = mine ? cx + cw - w - 6 : cx + 2;
            g.fill(bx, y, bx + w, y + h, mine ? 0xFF15506E : 0xFF1A2733);
            g.fill(mine ? bx + w - 2 : bx, y, mine ? bx + w : bx + 2, y + h, mine ? CYAN : 0xFF3A4A5A);
            int ty = y + 4;
            if (name) { g.drawString(font, (String) r[1], bx + 5, ty, CYAN, false); ty += 10; }
            for (FormattedCharSequence l : lines) { g.drawString(font, l, bx + 5, ty, TEXT, false); ty += 10; }
            y += h + 4;
        }
        endContent(y);
        drawScrollbar(g);
    }

    private static List<String> strings(ListTag l) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

    private void renderGroupNew(GuiGraphics g, int mx, int my) {
        g.drawString(font, "ชื่อกลุ่ม", cx + 2, cy + 2, MUTED, false);
        int y = cy + 36 - scroll;
        g.drawString(font, "เลือกสมาชิกจากรายชื่อ (" + groupPick.size() + ")", cx + 2, y, MUTED, false);
        y += 14;
        List<CompoundTag> cs = list("contacts");
        if (cs.isEmpty()) { g.drawString(font, "ยังไม่มีรายชื่อ — เพิ่มเบอร์เพื่อนก่อน", cx + 2, y, RED, false); y += 14; }
        for (CompoundTag c : cs) {
            String num = c.getString("num"), alias = c.getString("alias");
            boolean on = groupPick.contains(num);
            g.fill(cx + 2, y + 3, cx + 12, y + 13, on ? CYAN : 0xFF1A2733);
            if (on) g.drawString(font, "✔", cx + 3, y + 4, 0xFF07101A, false);
            g.drawString(font, alias, cx + 18, y + 4, TEXT, false);
            g.drawString(font, num, cx + 24 + font.width(alias), y + 4, MUTED, false);
            hit(cx, y, cw, 16, () -> { if (!groupPick.remove(num)) groupPick.add(num); });
            y += 18;
        }
        endContent(y);
    }

    // ---------- รายชื่อ ----------
    private void renderContacts(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 2;
        btn(g, cx + cw - 90, y, 88, 14, "+ เพิ่มเบอร์", S_PRIMARY, () -> { editNum = null; setApp(App.CONTACT_EDIT); }, mx, my, true);
        g.drawString(font, "เบอร์ฉัน: " + DatapadClient.state.getString("num"), cx + 2, y + 3, MUTED, false);
        y += 22;
        List<CompoundTag> cs = list("contacts");
        if (cs.isEmpty()) {
            g.drawCenteredString(font, "ยังไม่มีรายชื่อ", cx + cw / 2, y + 8, MUTED);
            g.drawCenteredString(font, "ขอเบอร์เพื่อน (ดูได้ในแอปตั้งค่าของเขา) แล้วกด + เพิ่มเบอร์", cx + cw / 2, y + 20, MUTED);
            y += 40;
        }
        for (CompoundTag c : cs) {
            String alias = c.getString("alias"), num = c.getString("num");
            avatar(g, cx + 2, y + 3, 20, alias, 0);
            if (c.getBoolean("online")) circle(g, cx + 20, y + 21, 3, GREEN);
            g.drawString(font, alias, cx + 28, y + 3, TEXT, false);
            g.drawString(font, num, cx + 28, y + 14, MUTED, false);
            int bx = cx + cw - 4;
            bx -= 30; btn(g, bx, y + 5, 28, 15, "ลบ", S_DANGER, () -> { CompoundTag d = new CompoundTag(); d.putString("num", num); DatapadClient.op("contact_del", d); }, mx, my, true);
            bx -= 30; btn(g, bx, y + 5, 28, 15, "แก้", S_GHOST, () -> { editNum = num; setApp(App.CONTACT_EDIT); }, mx, my, true);
            bx -= 32; btn(g, bx, y + 5, 30, 15, "แชท", S_PRIMARY, () -> { convId = null; dmNum = num; dmTitle = alias; setApp(App.CHAT); onState(); }, mx, my, true);
            bx -= 32; btn(g, bx, y + 5, 30, 15, "โทร", S_GOOD, () -> { call(num); }, mx, my, true);
            y += 28;
        }
        endContent(y);
        drawScrollbar(g);
    }

    private void renderContactEdit(GuiGraphics g, int mx, int my) {
        g.drawString(font, "เบอร์โทร (10 หลัก)", cx + 2, cy + 10, MUTED, false);
        g.drawString(font, "ชื่อที่จะเมม", cx + 2, cy + 44, MUTED, false);
        btn(g, cx + 2, cy + 82, 90, 17, "บันทึก", S_PRIMARY, this::submit, mx, my, true);
        g.drawString(font, "ต้องบันทึกเบอร์ก่อนถึงจะโทร/แชทได้", cx + 2, cy + 108, MUTED, false);
        g.drawString(font, "เบอร์ของเพื่อนดูได้ที่ ตั้งค่า ในโทรศัพท์ของเขา", cx + 2, cy + 120, MUTED, false);
        contentH = ch;
    }

    // ---------- ตั้งค่า ----------
    private void renderSettings(GuiGraphics g, int mx, int my) {
        int y = cy - scroll + 4;
        g.fill(cx, y, cx + cw, y + 50, 0x33101C28);
        g.fill(cx, y, cx + 2, y + 50, CYAN);
        g.drawString(font, "เบอร์ของฉัน — บอกเพื่อนเพื่อให้เขา add", cx + 8, y + 4, MUTED, false);
        g.pose().pushPose();
        g.pose().translate(cx + 8, y + 18, 0);
        g.pose().scale(2f, 2f, 1f);
        g.drawString(font, DatapadClient.state.getString("num"), 0, 0, TEXT, false);
        g.pose().popPose();
        btn(g, cx + cw - 60, y + 18, 56, 16, "คัดลอก", S_PRIMARY, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(DatapadClient.state.getString("num"));
            flash("คัดลอกเบอร์แล้ว");
        }, mx, my, true);
        y += 58;
        g.drawString(font, "ชื่อ: " + DatapadClient.state.getString("name"), cx + 4, y, ICE, false);
        y += 16;
        boolean ring = ClientSettings.DATAPAD_RINGTONE.get(), snd = ClientSettings.DATAPAD_NOTIFY_SOUND.get();
        btn(g, cx + 2, y, 130, 16, "ริงโทน: " + (ring ? "เปิด" : "ปิด"), ring ? S_PRIMARY : S_GHOST, () -> {
            ClientSettings.DATAPAD_RINGTONE.set(!ClientSettings.DATAPAD_RINGTONE.get()); ClientSettings.DATAPAD_RINGTONE.save();
        }, mx, my, true);
        btn(g, cx + 138, y, 140, 16, "เสียงแจ้งเตือน: " + (snd ? "เปิด" : "ปิด"), snd ? S_PRIMARY : S_GHOST, () -> {
            ClientSettings.DATAPAD_NOTIFY_SOUND.set(!ClientSettings.DATAPAD_NOTIFY_SOUND.get()); ClientSettings.DATAPAD_NOTIFY_SOUND.save();
        }, mx, my, true);
        y += 24;
        String acc = KeyBindings.CALL_ACCEPT_KEY.getTranslatedKeyMessage().getString(), end = KeyBindings.CALL_END_KEY.getTranslatedKeyMessage().getString();
        String[] info = {
                "เสียงในสาย (Plasmo Voice)",
                "• ปรับดัง/เบา: กด V → ระดับเสียง → \"โทรศัพท์\"",
                "• พูดในสายด้วยปุ่มพูดปกติ (คนข้างๆ ได้ยินด้วย)",
                "• อยากคุยลับ: ตั้งปุ่ม \"โทรศัพท์ (ส่วนตัว)\" ในเมนู Plasmo",
                "• รับสาย [" + acc + "]  วางสาย [" + end + "]",
        };
        for (int i = 0; i < info.length; i++) {
            g.drawString(font, info[i], cx + 4, y, i == 0 ? CYAN : MUTED, false);
            y += 11;
        }
        endContent(y);
        drawScrollbar(g);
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
                if (h.clip() && (my < cy || my >= cy + clipH || mx < cx || mx >= cx + cw)) continue;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.4f));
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
        scrollBy((int) (-delta * 20));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && input != null && (input.isFocused() || (input2 != null && input2.isFocused()))) {
            if (app != App.COMPOSE) submit();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && app != App.HOME) {
            back();
            return true;
        }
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
