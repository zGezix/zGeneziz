package com.example.isekaistatus.datapad;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.spawn.ModBlocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** ฝั่งเซิร์ฟของ Datapad: จัดการทุก action จากโทรศัพท์ */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class DatapadServer {
    private static final Random RND = new Random();
    public static final int MAX_IMAGE = 900_000, CHUNK = 30_000;
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final Map<UUID, Long> LAST_ACTION = new HashMap<>();

    private static final class Upload {
        int kind, total, next; String caption;
        final ByteArrayOutputStream buf = new ByteArrayOutputStream();
    }

    public static boolean hasDatapad(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) if (s.is(ModBlocks.DATAPAD.get())) return true;
        for (ItemStack s : p.getInventory().offhand) if (s.is(ModBlocks.DATAPAD.get())) return true;
        return false;
    }

    public static Path imageDir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("isekai_datapad").resolve("images");
    }

    public static boolean validImageName(String n) {
        return n != null && n.matches("[a-f0-9]{32}\\.jpg");
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        DatapadData d = DatapadData.get(p.server);
        if (d.numbers.containsKey(p.getUUID()) && !p.getGameProfile().getName().equals(d.names.get(p.getUUID()))) {
            d.names.put(p.getUUID(), p.getGameProfile().getName());
            d.setDirty();
        }
    }

    // ---------- ส่งข้อมูล ----------
    public static void toast(ServerPlayer p, String text) {
        ModMessages.sendToPlayer(new DatapadEventS2CPacket(3, "Datapad", text), p);
    }

    public static void notify(ServerPlayer p, int type, String title, String body) {
        ModMessages.sendToPlayer(new DatapadEventS2CPacket(type, title, body), p);
    }

    /** บอก client ว่าข้อมูลเปลี่ยน (ถ้าเปิดโทรศัพท์อยู่จะขอ sync ใหม่เอง) */
    public static void refresh(ServerPlayer p) {
        ModMessages.sendToPlayer(new DatapadEventS2CPacket(0, "", ""), p);
    }

    private static void refreshAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) refresh(p);
    }

    public static void sync(ServerPlayer p) {
        MinecraftServer server = p.server;
        DatapadData d = DatapadData.get(server);
        UUID me = p.getUUID();
        d.ensureNumber(me, RND);
        if (!p.getGameProfile().getName().equals(d.names.get(me))) { d.names.put(me, p.getGameProfile().getName()); d.setDirty(); }
        cleanupStories(server);

        CompoundTag t = new CompoundTag();
        t.putString("num", d.numbers.get(me));
        t.putString("name", p.getGameProfile().getName());
        t.putBoolean("op", p.hasPermissions(2));
        {
            ScannerData sd = ScannerData.get(server);
            ListTag dl = new ListTag();
            for (UUID u : sd.dex.getOrDefault(me, new LinkedHashSet<>())) dl.add(sd.card(u, d.names.getOrDefault(u, "?")));
            t.put("dex", dl);
            if (p.hasPermissions(2)) {
                ListTag pl = new ListTag();
                sd.profiles.forEach((u, pr) -> {
                    CompoundTag c = new CompoundTag();
                    c.putUUID("id", u); c.putString("mc", pr.mc); c.putString("name", pr.f.getOrDefault("name", ""));
                    pl.add(c);
                });
                t.put("profiles", pl);
            }
        }

        ListTag cl = new ListTag();
        d.contactsOf(me).forEach((num, alias) -> {
            CompoundTag c = new CompoundTag();
            UUID u = d.byNumber.get(num);
            c.putString("num", num); c.putString("alias", alias);
            c.putBoolean("online", u != null && server.getPlayerList().getPlayer(u) != null);
            cl.add(c);
        });
        t.put("contacts", cl);

        ListTag cv = new ListTag();
        d.convs.values().stream().filter(c -> c.members.contains(me))
                .sorted(Comparator.comparingLong(DatapadData.Conv::last).reversed()).forEach(c -> {
            CompoundTag x = new CompoundTag();
            x.putString("id", c.id);
            x.putBoolean("g", c.group);
            String title;
            if (c.group) title = c.name;
            else title = c.members.stream().filter(u -> !u.equals(me)).findFirst().map(u -> d.display(me, u)).orElse("?");
            x.putString("title", title);
            if (!c.group) c.members.stream().filter(u -> !u.equals(me)).findFirst()
                    .ifPresent(u -> x.putString("num", d.numbers.getOrDefault(u, "")));
            ListTag mem = new ListTag();
            for (UUID u : c.members) mem.add(StringTag.valueOf(d.display(me, u)));
            x.put("mem", mem);
            x.putLong("last", c.last());
            ListTag ml = new ListTag();
            int from = Math.max(0, c.msgs.size() - 80);
            for (int i = from; i < c.msgs.size(); i++) {
                DatapadData.Msg m = c.msgs.get(i);
                CompoundTag mm = new CompoundTag();
                mm.putBoolean("mine", m.from.equals(me));
                mm.putString("from", d.display(me, m.from));
                mm.putString("x", m.text);
                mm.putLong("t", m.time);
                ml.add(mm);
            }
            x.put("msgs", ml);
            cv.add(x);
        });
        t.put("convs", cv);

        ListTag pl = new ListTag();
        for (int i = d.posts.size() - 1, n = 0; i >= 0 && n < 50; i--, n++) {
            DatapadData.Post po = d.posts.get(i);
            CompoundTag x = new CompoundTag();
            x.putInt("id", po.id);
            x.putString("author", d.names.getOrDefault(po.author, "?"));
            x.putBoolean("mine", po.author.equals(me));
            x.putString("cap", po.caption);
            x.putString("img", po.image);
            x.putLong("t", po.time);
            x.putInt("likes", po.likes.size());
            x.putBoolean("liked", po.likes.contains(me));
            ListTag cm = new ListTag();
            for (DatapadData.Comment c : po.comments) {
                CompoundTag cc = new CompoundTag();
                cc.putString("from", d.names.getOrDefault(c.from, "?"));
                cc.putString("x", c.text);
                cc.putLong("t", c.time);
                cm.add(cc);
            }
            x.put("cm", cm);
            pl.add(x);
        }
        t.put("posts", pl);

        ListTag sl = new ListTag();
        for (DatapadData.Story s : d.stories) {
            CompoundTag x = new CompoundTag();
            x.putInt("id", s.id);
            x.putString("author", d.names.getOrDefault(s.author, "?"));
            x.putString("aid", s.author.toString());
            x.putBoolean("mine", s.author.equals(me));
            x.putString("img", s.image);
            x.putLong("t", s.time);
            sl.add(x);
        }
        t.put("stories", sl);

        ListTag calls = new ListTag();
        List<DatapadData.CallLog> logs = d.calls.getOrDefault(me, List.of());
        for (int i = logs.size() - 1; i >= 0; i--) {
            DatapadData.CallLog l = logs.get(i);
            CompoundTag x = new CompoundTag();
            x.putString("who", d.display(me, l.other));
            x.putString("num", d.numbers.getOrDefault(l.other, ""));
            x.putBoolean("out", l.out);
            x.putBoolean("missed", l.missed);
            x.putLong("t", l.time);
            calls.add(x);
        }
        t.put("calls", calls);
        t.putLong("now", System.currentTimeMillis());

        ModMessages.sendToPlayer(new DatapadStateS2CPacket(t), p);
    }

    private static String clean(String s, int max) {
        if (s == null) return "";
        s = s.replaceAll("[\\p{Cntrl}§]", "").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static boolean rateLimited(ServerPlayer p) {
        long now = System.currentTimeMillis();
        Long last = LAST_ACTION.get(p.getUUID());
        if (last != null && now - last < 150) return true;
        LAST_ACTION.put(p.getUUID(), now);
        return false;
    }

    // ---------- action ----------
    public static void handle(ServerPlayer p, String op, CompoundTag a) {
        MinecraftServer server = p.server;
        DatapadData d = DatapadData.get(server);
        UUID me = p.getUUID();
        d.ensureNumber(me, RND);
        if (!op.equals("sync") && rateLimited(p)) return;
        switch (op) {
            case "sync" -> { sync(p); return; }
            case "contact_add" -> {
                String num = DatapadData.normalize(a.getString("num"));
                String alias = clean(a.getString("alias"), 32);
                if (num == null) { toast(p, "เบอร์ต้องมี 5 หลัก"); return; }
                if (num.equals(d.numbers.get(me))) { toast(p, "นี่คือเบอร์ของคุณเอง"); return; }
                if (!d.byNumber.containsKey(num)) { toast(p, "ไม่พบเบอร์นี้ในระบบ"); return; }
                if (alias.isEmpty()) alias = num;
                d.contactsOf(me).put(num, alias);
                d.setDirty();
                toast(p, "บันทึก " + alias + " แล้ว");
            }
            case "contact_del" -> { d.contactsOf(me).remove(a.getString("num")); d.setDirty(); }
            case "dm_send" -> {
                String num = a.getString("num");
                UUID other = d.byNumber.get(num);
                if (other == null || !d.contactsOf(me).containsKey(num)) { toast(p, "ต้องบันทึกเบอร์ก่อนแชท"); return; }
                String id = DatapadData.dmId(me, other);
                DatapadData.Conv c = d.convs.get(id);
                if (c == null) {
                    c = new DatapadData.Conv();
                    c.id = id; c.group = false; c.name = "";
                    c.members.add(me); c.members.add(other);
                    d.convs.put(id, c);
                }
                String text = clean(a.getString("x"), 300);
                if (!text.isEmpty()) sendMsg(server, d, c, me, text);
                else d.setDirty();
            }
            case "msg_send" -> {
                DatapadData.Conv c = d.convs.get(a.getString("conv"));
                String text = clean(a.getString("x"), 300);
                if (c == null || !c.members.contains(me) || text.isEmpty()) return;
                sendMsg(server, d, c, me, text);
            }
            case "group_create" -> {
                String name = clean(a.getString("name"), 32);
                if (name.isEmpty()) { toast(p, "ตั้งชื่อกลุ่มก่อน"); return; }
                DatapadData.Conv c = new DatapadData.Conv();
                c.id = "g:" + d.nextId++; c.group = true; c.name = name;
                c.members.add(me);
                for (Tag t : a.getList("nums", Tag.TAG_STRING)) {
                    String num = t.getAsString();
                    UUID u = d.byNumber.get(num);
                    if (u != null && d.contactsOf(me).containsKey(num) && !c.members.contains(u)) c.members.add(u);
                }
                if (c.members.size() < 2) { toast(p, "เลือกสมาชิกอย่างน้อย 1 คน"); return; }
                d.convs.put(c.id, c);
                d.setDirty();
                sendMsg(server, d, c, me, "สร้างกลุ่ม \"" + name + "\"");
            }
            case "group_add" -> {
                DatapadData.Conv c = d.convs.get(a.getString("conv"));
                String num = a.getString("num");
                UUID u = d.byNumber.get(num);
                if (c == null || !c.group || !c.members.contains(me) || u == null || c.members.contains(u)) return;
                c.members.add(u);
                sendMsg(server, d, c, me, "เพิ่ม " + d.names.getOrDefault(u, num) + " เข้ากลุ่ม");
            }
            case "group_leave" -> {
                DatapadData.Conv c = d.convs.get(a.getString("conv"));
                if (c == null || !c.members.contains(me)) return;
                if (c.group) {
                    sendMsg(server, d, c, me, "ออกจากกลุ่ม");
                    c.members.remove(me);
                    if (c.members.isEmpty()) d.convs.remove(c.id);
                } else d.convs.remove(c.id);
                d.setDirty();
            }
            case "post_like" -> {
                DatapadData.Post po = findPost(d, a.getInt("id"));
                if (po == null) return;
                if (!po.likes.remove(me)) {
                    po.likes.add(me);
                    ServerPlayer au = server.getPlayerList().getPlayer(po.author);
                    if (au != null && !po.author.equals(me)) notify(au, 2, "IG", p.getGameProfile().getName() + " ถูกใจโพสต์ของคุณ");
                }
                d.setDirty();
            }
            case "post_comment" -> {
                DatapadData.Post po = findPost(d, a.getInt("id"));
                String text = clean(a.getString("x"), 200);
                if (po == null || text.isEmpty()) return;
                po.comments.add(new DatapadData.Comment(me, text, System.currentTimeMillis()));
                while (po.comments.size() > 100) po.comments.remove(0);
                d.setDirty();
                ServerPlayer au = server.getPlayerList().getPlayer(po.author);
                if (au != null && !po.author.equals(me)) notify(au, 2, "IG", p.getGameProfile().getName() + ": " + text);
            }
            case "post_del" -> {
                DatapadData.Post po = findPost(d, a.getInt("id"));
                if (po == null || !po.author.equals(me)) return;
                d.posts.remove(po);
                deleteImage(server, po.image);
                d.setDirty();
                refreshAll(server);
            }
            case "story_del" -> {
                int id = a.getInt("id");
                d.stories.removeIf(s -> s.id == id && s.author.equals(me));
                d.setDirty();
                refreshAll(server);
            }
            case "call" -> {
                String num = a.getString("num");
                UUID u = d.byNumber.get(num);
                if (u == null || !d.contactsOf(me).containsKey(num)) { toast(p, "ต้องบันทึกเบอร์ก่อนโทร"); return; }
                CallManager.start(p, u);
            }
            case "call_accept" -> CallManager.accept(p);
            case "call_end" -> CallManager.hangUp(server, me);
            case "call_mute" -> { CallManager.toggleMute(p); return; }
            case "scan" -> { scan(p, a); return; }
            case "dex_save" -> {
                UUID u = a.getUUID("id");
                Set<UUID> recent = SCANNED.get(me);
                if (recent == null || !recent.contains(u)) return;
                ScannerData sd = ScannerData.get(server);
                if (sd.dex.computeIfAbsent(me, k -> new LinkedHashSet<>()).add(u)) { sd.setDirty(); toast(p, "เก็บลงสมุดสแกนแล้ว"); }
            }
            case "dex_del" -> {
                ScannerData sd = ScannerData.get(server);
                Set<UUID> set = sd.dex.get(me);
                if (set != null && set.remove(a.getUUID("id"))) sd.setDirty();
            }
            case "prof_get" -> { if (p.hasPermissions(2)) profileGet(p, a.getString("mc")); return; }
            case "prof_set" -> {
                if (!p.hasPermissions(2)) return;
                ScannerData sd = ScannerData.get(server);
                UUID u = a.getUUID("id");
                ScannerData.Profile pr = sd.profiles.computeIfAbsent(u, k -> new ScannerData.Profile());
                pr.mc = clean(a.getString("mc"), 16);
                pr.f.clear();
                for (int i = 0; i < ScannerData.FIELDS.length; i++) {
                    String v = clean(a.getString(ScannerData.FIELDS[i]), ScannerData.MAX_LEN[i]);
                    if (!v.isBlank()) pr.f.put(ScannerData.FIELDS[i], v);
                }
                sd.setDirty();
                toast(p, "บันทึกข้อมูลของ " + pr.mc + " แล้ว");
                refreshAll(server);
                return;
            }
            case "prof_del" -> {
                if (!p.hasPermissions(2)) return;
                ScannerData sd = ScannerData.get(server);
                if (sd.profiles.remove(a.getUUID("id")) != null) { sd.setDirty(); toast(p, "ลบข้อมูลแล้ว"); refreshAll(server); }
                return;
            }
            default -> { return; }
        }
        sync(p);
    }

    private static DatapadData.Post findPost(DatapadData d, int id) {
        for (DatapadData.Post po : d.posts) if (po.id == id) return po;
        return null;
    }

    private static void sendMsg(MinecraftServer server, DatapadData d, DatapadData.Conv c, UUID from, String text) {
        c.msgs.add(new DatapadData.Msg(from, text, System.currentTimeMillis()));
        while (c.msgs.size() > DatapadData.MAX_MSGS) c.msgs.remove(0);
        d.setDirty();
        for (UUID u : c.members) {
            if (u.equals(from)) continue;
            ServerPlayer o = server.getPlayerList().getPlayer(u);
            if (o == null) continue;
            String who = d.display(u, from);
            notify(o, 1, c.group ? c.name : who, c.group ? who + ": " + text : text);
        }
    }

    // ---------- Scanner ----------
    private static final Map<UUID, Set<UUID>> SCANNED = new HashMap<>();

    private static void scan(ServerPlayer p, CompoundTag a) {
        if (!a.hasUUID("id")) return;
        ServerPlayer t = p.server.getPlayerList().getPlayer(a.getUUID("id"));
        if (t == null || t == p || t.level() != p.level() || t.distanceToSqr(p) > 64 * 64 || t.isSpectator()) {
            toast(p, "สแกนไม่สำเร็จ — ไม่พบเป้าหมาย");
            return;
        }
        SCANNED.computeIfAbsent(p.getUUID(), k -> new LinkedHashSet<>()).add(t.getUUID());
        CompoundTag card = ScannerData.get(p.server).card(t.getUUID(), t.getGameProfile().getName());
        card.putBoolean("saved", ScannerData.get(p.server).dex.getOrDefault(p.getUUID(), new LinkedHashSet<>()).contains(t.getUUID()));
        ModMessages.sendToPlayer(new ScanResultS2CPacket(card), p);
    }

    private static void profileGet(ServerPlayer p, String name) {
        name = name.trim();
        if (!name.matches("[A-Za-z0-9_]{1,16}")) { toast(p, "ID Minecraft ไม่ถูกต้อง"); return; }
        MinecraftServer server = p.server;
        UUID id = null; String real = name;
        ServerPlayer on = server.getPlayerList().getPlayerByName(name);
        if (on != null) { id = on.getUUID(); real = on.getGameProfile().getName(); }
        else if (server.getProfileCache() != null) {
            var gp = server.getProfileCache().get(name).orElse(null);
            if (gp != null) { id = gp.getId(); real = gp.getName(); }
        }
        if (id == null) {
            ScannerData sd = ScannerData.get(server);
            for (var e : sd.profiles.entrySet()) if (e.getValue().mc.equalsIgnoreCase(name)) { id = e.getKey(); real = e.getValue().mc; }
        }
        if (id == null) { toast(p, "ไม่พบผู้เล่น " + name + " (ต้องเคยเข้าเซิร์ฟนี้)"); return; }
        CompoundTag card = ScannerData.get(server).card(id, real);
        card.putString("mc", real);
        card.putBoolean("edit", true);
        ModMessages.sendToPlayer(new ScanResultS2CPacket(card), p);
    }

    // ---------- รูปภาพ ----------
    public static void upload(ServerPlayer p, int kind, String caption, int index, int total, byte[] data) {
        if (total < 1 || total > MAX_IMAGE / CHUNK + 1 || data.length > CHUNK) return;
        Upload up = UPLOADS.get(p.getUUID());
        if (index == 0) {
            up = new Upload();
            up.kind = kind; up.total = total; up.caption = clean(caption, 200);
            UPLOADS.put(p.getUUID(), up);
        }
        if (up == null || index != up.next || total != up.total) { UPLOADS.remove(p.getUUID()); return; }
        up.buf.write(data, 0, data.length);
        up.next++;
        if (up.buf.size() > MAX_IMAGE) { UPLOADS.remove(p.getUUID()); toast(p, "รูปใหญ่เกินไป"); return; }
        if (up.next < up.total) return;
        UPLOADS.remove(p.getUUID());
        byte[] img = up.buf.toByteArray();
        if (img.length < 4 || (img[0] & 0xFF) != 0xFF || (img[1] & 0xFF) != 0xD8) { toast(p, "ไฟล์รูปไม่ถูกต้อง"); return; }

        MinecraftServer server = p.server;
        String name = UUID.randomUUID().toString().replace("-", "") + ".jpg";
        try {
            Path dir = imageDir(server);
            Files.createDirectories(dir);
            Files.write(dir.resolve(name), img);
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.error("[Datapad] save image failed", e);
            toast(p, "บันทึกรูปไม่สำเร็จ");
            return;
        }
        DatapadData d = DatapadData.get(server);
        if (up.kind == 1) {
            DatapadData.Story s = new DatapadData.Story();
            s.id = d.nextId++; s.author = p.getUUID(); s.image = name; s.time = System.currentTimeMillis();
            d.stories.add(s);
            toast(p, "ลงสตอรี่แล้ว (หายใน 24 ชม.)");
        } else {
            DatapadData.Post po = new DatapadData.Post();
            po.id = d.nextId++; po.author = p.getUUID(); po.caption = up.caption; po.image = name; po.time = System.currentTimeMillis();
            d.posts.add(po);
            while (d.posts.size() > DatapadData.MAX_POSTS) deleteImage(server, d.posts.remove(0).image);
            toast(p, "โพสต์แล้ว");
            for (ServerPlayer o : server.getPlayerList().getPlayers())
                if (!o.getUUID().equals(p.getUUID()) && d.numbers.containsKey(o.getUUID()))
                    notify(o, 2, "IG", p.getGameProfile().getName() + " โพสต์รูปใหม่");
        }
        d.setDirty();
        sync(p);
        refreshAll(server);
    }

    public static void requestImage(ServerPlayer p, String name) {
        if (!validImageName(name)) return;
        try {
            Path f = imageDir(p.server).resolve(name);
            byte[] data = Files.exists(f) ? Files.readAllBytes(f) : new byte[0];
            ModMessages.sendToPlayer(new ImageDataS2CPacket(name, data), p);
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.warn("[Datapad] read image failed {}", name);
        }
    }

    private static void deleteImage(MinecraftServer server, String name) {
        if (!validImageName(name)) return;
        try { Files.deleteIfExists(imageDir(server).resolve(name)); } catch (Exception ignored) {}
    }

    /** สตอรี่หมดอายุ → ลบไฟล์รูปด้วย */
    public static void cleanupStories(MinecraftServer server) {
        DatapadData d = DatapadData.get(server);
        long now = System.currentTimeMillis();
        for (DatapadData.Story s : new ArrayList<>(d.stories)) {
            if (now - s.time > DatapadData.STORY_MS) { deleteImage(server, s.image); d.stories.remove(s); d.setDirty(); }
        }
    }

    @SubscribeEvent
    public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent e) {
        cleanupStories(e.getServer());
    }

    private DatapadServer() {}
}
