package com.example.isekaistatus.datapad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** ข้อมูลผู้เล่นสำหรับแอป Scanner (OP เป็นคนกรอก) + สมุดสะสมของแต่ละคน */
public class ScannerData extends SavedData {
    private static final String NAME = "isekai_scanner";
    /** ลำดับช่องข้อมูล (ช่องที่ว่างจะไม่แสดง) */
    public static final String[] FIELDS = {"name", "age", "gender", "race", "dim", "world", "height", "weight", "style", "bio"};
    public static final int[] MAX_LEN = {32, 16, 16, 32, 32, 32, 16, 16, 64, 400};

    public static final class Profile {
        public String mc = "";
        public final Map<String, String> f = new LinkedHashMap<>();
    }

    public final Map<UUID, Profile> profiles = new LinkedHashMap<>();
    public final Map<UUID, LinkedHashSet<UUID>> dex = new HashMap<>();

    public static ScannerData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ScannerData::load, ScannerData::new, NAME);
    }

    public CompoundTag card(UUID id, String fallbackName) {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        Profile p = profiles.get(id);
        t.putString("mc", p != null && !p.mc.isEmpty() ? p.mc : fallbackName);
        if (p != null) for (String k : FIELDS) { String v = p.f.get(k); if (v != null && !v.isBlank()) t.putString(k, v); }
        return t;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag pl = new ListTag();
        profiles.forEach((id, p) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id); c.putString("mc", p.mc);
            p.f.forEach(c::putString);
            pl.add(c);
        });
        tag.put("profiles", pl);
        ListTag dl = new ListTag();
        dex.forEach((owner, set) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("o", owner);
            ListTag l = new ListTag();
            for (UUID u : set) l.add(StringTag.valueOf(u.toString()));
            c.put("l", l);
            dl.add(c);
        });
        tag.put("dex", dl);
        return tag;
    }

    public static ScannerData load(CompoundTag tag) {
        ScannerData d = new ScannerData();
        for (Tag x : tag.getList("profiles", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Profile p = new Profile();
            p.mc = c.getString("mc");
            for (String k : FIELDS) if (c.contains(k)) p.f.put(k, c.getString(k));
            d.profiles.put(c.getUUID("id"), p);
        }
        for (Tag x : tag.getList("dex", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            LinkedHashSet<UUID> set = new LinkedHashSet<>();
            for (Tag s : c.getList("l", Tag.TAG_STRING)) try { set.add(UUID.fromString(s.getAsString())); } catch (Exception ignored) {}
            d.dex.put(c.getUUID("o"), set);
        }
        return d;
    }
}
