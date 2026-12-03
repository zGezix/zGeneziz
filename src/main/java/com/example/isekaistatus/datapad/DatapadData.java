package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** ข้อมูลโทรศัพท์ Datapad ทั้งเซิร์ฟ: เบอร์, รายชื่อติดต่อ, แชท, โพสต์ IG, สตอรี่, ประวัติการโทร */
public class DatapadData extends SavedData {
    private static final String NAME = "isekaistatus_datapad";
    public static final int MAX_MSGS = 200, MAX_POSTS = 200, MAX_CALLS = 30;
    public static final long STORY_MS = 24L * 3600 * 1000;

    public static final class Msg {
        public UUID from; public String text; public long time;
        Msg(UUID f, String t, long tm) { from = f; text = t; time = tm; }
    }
    public static final class Conv {
        public String id, name; public boolean group; public final List<UUID> members = new ArrayList<>();
        public final List<Msg> msgs = new ArrayList<>();
        public long last() { return msgs.isEmpty() ? 0 : msgs.get(msgs.size() - 1).time; }
    }
    public static final class Comment {
        public UUID from; public String text; public long time;
        Comment(UUID f, String t, long tm) { from = f; text = t; time = tm; }
    }
    public static final class Post {
        public int id; public UUID author; public String caption, image; public long time;
        public final Set<UUID> likes = new LinkedHashSet<>();
        public final List<Comment> comments = new ArrayList<>();
    }
    public static final class Story {
        public int id; public UUID author; public String image; public long time;
    }
    public static final class CallLog {
        public UUID other; public boolean out, missed; public long time;
        CallLog(UUID o, boolean out, boolean missed, long t) { other = o; this.out = out; this.missed = missed; time = t; }
    }

    public final Map<UUID, String> numbers = new HashMap<>();
    public final Map<String, UUID> byNumber = new HashMap<>();
    public final Map<UUID, String> names = new HashMap<>();
    public final Map<UUID, LinkedHashMap<String, String>> contacts = new HashMap<>();
    public final Map<String, Conv> convs = new LinkedHashMap<>();
    public final List<Post> posts = new ArrayList<>();
    public final List<Story> stories = new ArrayList<>();
    public final Map<UUID, List<CallLog>> calls = new HashMap<>();
    public int nextId = 1;

    public static DatapadData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DatapadData::load, DatapadData::new, NAME);
    }

    // ---------- เบอร์ ----------
    public String ensureNumber(UUID id, Random rnd) {
        String n = numbers.get(id);
        if (n != null) return n;
        do {
            n = String.format("%05d", rnd.nextInt(100000));
        } while (byNumber.containsKey(n));
        numbers.put(id, n);
        byNumber.put(n, id);
        setDirty();
        return n;
    }

    public static String normalize(String raw) {
        String d = raw == null ? "" : raw.replaceAll("[^0-9]", "");
        return d.length() == 5 ? d : null;
    }

    public Map<String, String> contactsOf(UUID id) {
        return contacts.computeIfAbsent(id, k -> new LinkedHashMap<>());
    }

    /** ชื่อที่ viewer เห็นสำหรับคนนี้: ชื่อที่เมมไว้ ถ้าไม่ได้เมม = เบอร์ */
    public String display(UUID viewer, UUID who) {
        if (viewer.equals(who)) return "ฉัน";
        String num = numbers.get(who);
        if (num == null) return names.getOrDefault(who, "?");
        String alias = contactsOf(viewer).get(num);
        return alias != null ? alias : num;
    }

    public static String dmId(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? "dm:" + a + ":" + b : "dm:" + b + ":" + a;
    }

    public void addCall(UUID who, UUID other, boolean out, boolean missed) {
        List<CallLog> l = calls.computeIfAbsent(who, k -> new ArrayList<>());
        l.add(new CallLog(other, out, missed, System.currentTimeMillis()));
        while (l.size() > MAX_CALLS) l.remove(0);
        setDirty();
    }

    public void pruneStories() {
        long now = System.currentTimeMillis();
        if (stories.removeIf(s -> now - s.time > STORY_MS)) setDirty();
    }

    // ---------- บันทึก/โหลด ----------
    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("next", nextId);
        ListTag nums = new ListTag();
        numbers.forEach((u, n) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("u", u); c.putString("n", n); c.putString("name", names.getOrDefault(u, ""));
            LinkedHashMap<String, String> ct = contacts.get(u);
            if (ct != null) {
                ListTag cl = new ListTag();
                ct.forEach((num, alias) -> { CompoundTag e = new CompoundTag(); e.putString("n", num); e.putString("a", alias); cl.add(e); });
                c.put("contacts", cl);
            }
            List<CallLog> logs = calls.get(u);
            if (logs != null) {
                ListTag ll = new ListTag();
                for (CallLog l : logs) {
                    CompoundTag e = new CompoundTag();
                    e.putUUID("o", l.other); e.putBoolean("out", l.out); e.putBoolean("m", l.missed); e.putLong("t", l.time);
                    ll.add(e);
                }
                c.put("calls", ll);
            }
            nums.add(c);
        });
        tag.put("players", nums);

        ListTag cl = new ListTag();
        for (Conv cv : convs.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", cv.id); c.putString("name", cv.name == null ? "" : cv.name); c.putBoolean("g", cv.group);
            ListTag mem = new ListTag();
            for (UUID u : cv.members) mem.add(StringTag.valueOf(u.toString()));
            c.put("mem", mem);
            ListTag ml = new ListTag();
            for (Msg m : cv.msgs) {
                CompoundTag e = new CompoundTag();
                e.putUUID("f", m.from); e.putString("x", m.text); e.putLong("t", m.time);
                ml.add(e);
            }
            c.put("msgs", ml);
            cl.add(c);
        }
        tag.put("convs", cl);

        ListTag pl = new ListTag();
        for (Post p : posts) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", p.id); c.putUUID("a", p.author); c.putString("c", p.caption); c.putString("i", p.image); c.putLong("t", p.time);
            ListTag lk = new ListTag();
            for (UUID u : p.likes) lk.add(StringTag.valueOf(u.toString()));
            c.put("likes", lk);
            ListTag cm = new ListTag();
            for (Comment m : p.comments) {
                CompoundTag e = new CompoundTag();
                e.putUUID("f", m.from); e.putString("x", m.text); e.putLong("t", m.time);
                cm.add(e);
            }
            c.put("cm", cm);
            pl.add(c);
        }
        tag.put("posts", pl);

        ListTag sl = new ListTag();
        for (Story s : stories) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", s.id); c.putUUID("a", s.author); c.putString("i", s.image); c.putLong("t", s.time);
            sl.add(c);
        }
        tag.put("stories", sl);
        return tag;
    }

    public static DatapadData load(CompoundTag tag) {
        DatapadData d = new DatapadData();
        d.nextId = Math.max(1, tag.getInt("next"));
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            UUID u = c.getUUID("u");
            String n = c.getString("n");
            d.numbers.put(u, n); d.byNumber.put(n, u);
            if (!c.getString("name").isEmpty()) d.names.put(u, c.getString("name"));
            LinkedHashMap<String, String> ct = new LinkedHashMap<>();
            for (Tag e : c.getList("contacts", Tag.TAG_COMPOUND)) ct.put(((CompoundTag) e).getString("n"), ((CompoundTag) e).getString("a"));
            if (!ct.isEmpty()) d.contacts.put(u, ct);
            List<CallLog> logs = new ArrayList<>();
            for (Tag e : c.getList("calls", Tag.TAG_COMPOUND)) {
                CompoundTag x = (CompoundTag) e;
                logs.add(new CallLog(x.getUUID("o"), x.getBoolean("out"), x.getBoolean("m"), x.getLong("t")));
            }
            if (!logs.isEmpty()) d.calls.put(u, logs);
        }
        for (Tag t : tag.getList("convs", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Conv cv = new Conv();
            cv.id = c.getString("id"); cv.name = c.getString("name"); cv.group = c.getBoolean("g");
            for (Tag m : c.getList("mem", Tag.TAG_STRING)) cv.members.add(UUID.fromString(m.getAsString()));
            for (Tag m : c.getList("msgs", Tag.TAG_COMPOUND)) {
                CompoundTag x = (CompoundTag) m;
                cv.msgs.add(new Msg(x.getUUID("f"), x.getString("x"), x.getLong("t")));
            }
            d.convs.put(cv.id, cv);
        }
        for (Tag t : tag.getList("posts", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Post p = new Post();
            p.id = c.getInt("id"); p.author = c.getUUID("a"); p.caption = c.getString("c"); p.image = c.getString("i"); p.time = c.getLong("t");
            for (Tag m : c.getList("likes", Tag.TAG_STRING)) p.likes.add(UUID.fromString(m.getAsString()));
            for (Tag m : c.getList("cm", Tag.TAG_COMPOUND)) {
                CompoundTag x = (CompoundTag) m;
                p.comments.add(new Comment(x.getUUID("f"), x.getString("x"), x.getLong("t")));
            }
            d.posts.add(p);
        }
        for (Tag t : tag.getList("stories", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Story s = new Story();
            s.id = c.getInt("id"); s.author = c.getUUID("a"); s.image = c.getString("i"); s.time = c.getLong("t");
            d.stories.add(s);
        }
        d.migrateNumbers();
        return d;
    }

    /** เปลี่ยนเบอร์แบบเก่า (10 หลัก) เป็น 5 หลัก พร้อมแก้รายชื่อติดต่อของทุกคน */
    private void migrateNumbers() {
        Map<String, String> remap = new HashMap<>();
        Random rnd = new Random();
        for (UUID u : new ArrayList<>(numbers.keySet())) {
            String old = numbers.get(u);
            if (old.matches("\\d{5}")) continue;
            byNumber.remove(old);
            numbers.remove(u);
            remap.put(old, ensureNumber(u, rnd));
        }
        if (remap.isEmpty()) return;
        for (LinkedHashMap<String, String> ct : contacts.values()) {
            LinkedHashMap<String, String> copy = new LinkedHashMap<>(ct);
            ct.clear();
            copy.forEach((num, alias) -> ct.put(remap.getOrDefault(num, num), alias.equals(num) ? remap.getOrDefault(num, num) : alias));
        }
        setDirty();
    }
}
