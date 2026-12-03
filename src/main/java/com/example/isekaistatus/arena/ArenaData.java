package com.example.isekaistatus.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** โซนสนามประลอง (colosseum) — เก็บใน world/data/isekaistatus_arenas.dat */
public class ArenaData extends SavedData {
    private static final String NAME = "isekaistatus_arenas";

    public record Arena(String name, ResourceKey<Level> dimension, AABB box) {
        public boolean contains(ResourceKey<Level> dim, Vec3 pos) {
            return dimension.equals(dim) && box.contains(pos);
        }
    }

    private final Map<String, Arena> arenas = new LinkedHashMap<>();

    public static ArenaData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ArenaData::load, ArenaData::new, NAME);
    }

    public void put(String name, ResourceKey<Level> dim, BlockPos a, BlockPos b) {
        AABB box = new AABB(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1);
        arenas.put(name, new Arena(name, dim, box));
        setDirty();
    }

    public boolean remove(String name) {
        net.minecraft.server.MinecraftServer srv = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (srv != null && arenas.containsKey(name)) ArenaStructures.clear(srv, name);
        boolean r = arenas.remove(name) != null;
        if (r) setDirty();
        return r;
    }

    public Collection<Arena> all() {
        return arenas.values();
    }

    @Nullable
    public Arena find(ResourceKey<Level> dim, Vec3 pos) {
        for (Arena a : arenas.values()) if (a.contains(dim, pos)) return a;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Arena a : arenas.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("name", a.name());
            t.putString("dim", a.dimension().location().toString());
            t.putDouble("x0", a.box().minX); t.putDouble("y0", a.box().minY); t.putDouble("z0", a.box().minZ);
            t.putDouble("x1", a.box().maxX); t.putDouble("y1", a.box().maxY); t.putDouble("z1", a.box().maxZ);
            list.add(t);
        }
        tag.put("arenas", list);
        return tag;
    }

    public static ArenaData load(CompoundTag tag) {
        ArenaData d = new ArenaData();
        ListTag list = tag.getList("arenas", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ResourceLocation dimId = ResourceLocation.tryParse(t.getString("dim"));
            if (dimId == null) continue;
            String name = t.getString("name");
            d.arenas.put(name, new Arena(name, ResourceKey.create(Registries.DIMENSION, dimId),
                    new AABB(t.getDouble("x0"), t.getDouble("y0"), t.getDouble("z0"), t.getDouble("x1"), t.getDouble("y1"), t.getDouble("z1"))));
        }
        return d;
    }
}
