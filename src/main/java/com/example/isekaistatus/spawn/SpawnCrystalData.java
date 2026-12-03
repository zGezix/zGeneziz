package com.example.isekaistatus.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * รายชื่อคริสตัลจุดเกิดทั้งหมดในเซิร์ฟ (ทุกมิติ) และทีมที่ผูกไว้
 * เก็บใน world/data/isekaistatus_spawn_crystals.dat — ค้นหาได้โดยไม่ต้องโหลด chunk
 */
public class SpawnCrystalData extends SavedData {
    public static final int MAX_TEAMS = 5;
    private static final String NAME = "isekaistatus_spawn_crystals";

    public static final class Entry {
        public final ResourceKey<Level> dimension;
        public final BlockPos pos;
        public CrystalType type;
        public final List<String> teams = new ArrayList<>();

        Entry(ResourceKey<Level> dimension, BlockPos pos, CrystalType type) {
            this.dimension = dimension;
            this.pos = pos;
            this.type = type;
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public static SpawnCrystalData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SpawnCrystalData::load, SpawnCrystalData::new, NAME);
    }

    private static String key(ResourceKey<Level> dim, BlockPos pos) {
        return dim.location() + "|" + pos.asLong();
    }

    public Entry getOrCreate(ResourceKey<Level> dim, BlockPos pos, CrystalType type) {
        Entry e = entries.computeIfAbsent(key(dim, pos), k -> new Entry(dim, pos.immutable(), type));
        if (e.type != type) e.type = type;
        setDirty();
        return e;
    }

    @Nullable
    public Entry get(ResourceKey<Level> dim, BlockPos pos) {
        return entries.get(key(dim, pos));
    }

    public void remove(ResourceKey<Level> dim, BlockPos pos) {
        if (entries.remove(key(dim, pos)) != null) setDirty();
    }

    public Collection<Entry> all() {
        return entries.values();
    }

    /** หา crystal ของทีม: ถ้ามีหลายจุด เลือกจุดที่อยู่มิติเดียวกันและใกล้ที่สุดก่อน */
    @Nullable
    public Entry findForTeam(String team, ResourceKey<Level> preferDim, BlockPos near) {
        Entry best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entry e : entries.values()) {
            if (!e.teams.contains(team)) continue;
            double score = e.dimension.equals(preferDim) ? e.pos.distSqr(near) : 1.0e15;
            if (best == null || score < bestScore) {
                best = e;
                bestScore = score;
            }
        }
        return best;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : entries.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("dim", e.dimension.location().toString());
            t.putLong("pos", e.pos.asLong());
            t.putString("type", e.type.id);
            ListTag teams = new ListTag();
            for (String s : e.teams) teams.add(StringTag.valueOf(s));
            t.put("teams", teams);
            list.add(t);
        }
        tag.put("crystals", list);
        return tag;
    }

    public static SpawnCrystalData load(CompoundTag tag) {
        SpawnCrystalData data = new SpawnCrystalData();
        ListTag list = tag.getList("crystals", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ResourceLocation dimId = ResourceLocation.tryParse(t.getString("dim"));
            if (dimId == null) continue;
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, dimId);
            BlockPos pos = BlockPos.of(t.getLong("pos"));
            Entry e = new Entry(dim, pos, CrystalType.byId(t.getString("type")));
            ListTag teams = t.getList("teams", Tag.TAG_STRING);
            for (int j = 0; j < teams.size() && e.teams.size() < MAX_TEAMS; j++) e.teams.add(teams.getString(j));
            data.entries.put(key(dim, pos), e);
        }
        return data;
    }
}
