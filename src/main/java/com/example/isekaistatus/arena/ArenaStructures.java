package com.example.isekaistatus.arena;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import javax.annotation.Nullable;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * สิ่งปลูกสร้างในสนาม: บล็อกจริง ทุบ/ระเบิดไม่พัง (ยกเว้น OP โหมดครีเอทีฟ)
 * - พรีเซ็ตในตัว 4 แบบ (ปรับขนาดตามรัศมีสนาม)
 * - พรีเซ็ตจากไฟล์: config/isekaistatus/arena_presets/*.nbt (Axiom: File > Export Minecraft Structure NBT, structure block)
 *   หรือ *.schem (WorldEdit / Sponge v2-v3)
 * - วางแบบค่อยๆ ผุดขึ้นจากพื้น และคืนพื้นที่เดิมเมื่อล้าง/ลบสนาม
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class ArenaStructures {
    public record Preset(String id, String display) {}

    private static final List<Preset> BUILTIN = List.of(
            new Preset("ruins", "ซากปรักหักพัง"),
            new Preset("fortress", "ป้อมปราการ"),
            new Preset("crystal", "สวนคริสตัล"),
            new Preset("cyber", "ไซเบอร์"));
    private static final int MAX_BLOCKS = 40_000;

    // ---------- รายการพรีเซ็ต ----------
    public static Path presetDir() {
        Path p = FMLPaths.CONFIGDIR.get().resolve("isekaistatus").resolve("arena_presets");
        try { Files.createDirectories(p); } catch (Exception ignored) {}
        return p;
    }

    public static List<Preset> presets() {
        List<Preset> out = new ArrayList<>(BUILTIN);
        try (Stream<Path> s = Files.list(presetDir())) {
            s.filter(f -> { String n = f.getFileName().toString().toLowerCase(Locale.ROOT); return n.endsWith(".nbt") || n.endsWith(".schem"); })
                    .sorted().forEach(f -> {
                        String n = f.getFileName().toString();
                        out.add(new Preset("file:" + n, n.substring(0, n.lastIndexOf('.')) + " (ไฟล์)"));
                    });
        } catch (Exception ignored) {}
        return out;
    }

    public static String display(String id) {
        if (id == null || id.isEmpty() || id.equals("none")) return "ไม่มี";
        for (Preset p : BUILTIN) if (p.id().equals(id)) return p.display();
        if (id.startsWith("file:")) { String n = id.substring(5); int i = n.lastIndexOf('.'); return (i > 0 ? n.substring(0, i) : n) + " (ไฟล์)"; }
        return id;
    }

    public static String current(MinecraftServer server, String arena) {
        Placed p = Data.get(server).placed.get(arena);
        return p == null ? "none" : p.preset;
    }

    // ---------- วาง / ล้าง ----------
    /** วางสิ่งปลูกสร้าง (ล้างของเดิมก่อน) — คืนข้อความผลลัพธ์ */
    public static String place(MinecraftServer server, String arenaName, String presetId) {
        ArenaData.Arena arena = null;
        for (ArenaData.Arena a : ArenaData.get(server).all()) if (a.name().equals(arenaName)) arena = a;
        if (arena == null) return "ไม่พบสนาม " + arenaName;
        clear(server, arenaName);
        if (presetId == null || presetId.isEmpty() || presetId.equals("none")) return "ล้างสิ่งปลูกสร้างในสนาม " + arenaName + " แล้ว";
        ServerLevel level = server.getLevel(arena.dimension());
        if (level == null) return "ไม่พบมิติของสนาม";

        Gen g = new Gen(level, arena.box(), arenaName.hashCode() * 31L + presetId.hashCode());
        try {
            switch (presetId) {
                case "ruins" -> ruins(g);
                case "fortress" -> fortress(g);
                case "crystal" -> crystal(g);
                case "cyber" -> cyber(g);
                default -> {
                    if (!presetId.startsWith("file:")) return "ไม่รู้จักพรีเซ็ต " + presetId;
                    String err = fromFile(g, presetDir().resolve(presetId.substring(5)));
                    if (err != null) return err;
                }
            }
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.error("[Arena] preset failed", e);
            return "สร้างพรีเซ็ตไม่สำเร็จ: " + e.getMessage();
        }
        if (g.out.isEmpty()) return "พรีเซ็ตนี้ไม่มีบล็อกที่วางได้";
        if (g.out.size() > MAX_BLOCKS) return "พรีเซ็ตใหญ่เกินไป (" + g.out.size() + " บล็อก, สูงสุด " + MAX_BLOCKS + ")";

        // บันทึกของเดิมก่อนวาง
        Data data = Data.get(server);
        Placed placed = new Placed(arena.dimension(), presetId);
        List<Map.Entry<BlockPos, BlockState>> queue = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> en : g.out.entrySet()) {
            BlockPos pos = en.getKey();
            if (isProtected(level, pos)) continue;
            BlockState old = level.getBlockState(pos);
            if (old.is(Blocks.BEDROCK) || old == en.getValue()) continue;
            BlockEntity be = level.getBlockEntity(pos);
            placed.saved.add(new Saved(pos.asLong(), NbtUtils.writeBlockState(old), be == null ? null : be.saveWithFullMetadata()));
            queue.add(en);
        }
        data.placed.put(arenaName, placed);
        data.setDirty();
        dirtyCache = true;

        BlockPos center = BlockPos.containing(arena.box().getCenter());
        queue.sort(Comparator.<Map.Entry<BlockPos, BlockState>>comparingInt(e -> e.getKey().getY())
                .thenComparingDouble(e -> e.getKey().distSqr(center)));
        PENDING.add(new Pending(arenaName, level, queue, g.be));
        level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.9f, 0.6f);
        return "กำลังเสก \"" + display(presetId) + "\" ในสนาม " + arenaName + " (" + queue.size() + " บล็อก)";
    }

    /** คืนพื้นที่เดิมของสนาม */
    public static void clear(MinecraftServer server, String arenaName) {
        PENDING.removeIf(p -> p.arena.equals(arenaName));
        Data data = Data.get(server);
        Placed placed = data.placed.remove(arenaName);
        if (placed == null) return;
        data.setDirty();
        dirtyCache = true;
        ServerLevel level = server.getLevel(placed.dim);
        if (level == null) return;
        HolderLookup<Block> blocks = level.holderLookup(Registries.BLOCK);
        List<Saved> list = new ArrayList<>(placed.saved);
        list.sort(Comparator.comparingInt((Saved s) -> BlockPos.of(s.pos).getY()).reversed());
        for (Saved s : list) {
            BlockPos pos = BlockPos.of(s.pos);
            BlockState old = NbtUtils.readBlockState(blocks, s.state);
            level.setBlock(pos, old, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (s.be != null) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be != null) { be.load(s.be); be.setChanged(); }
            }
            if (level.random.nextInt(12) == 0)
                level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
        }
        level.playSound(null, BlockPos.of(list.isEmpty() ? 0 : list.get(0).pos), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    // ---------- วางทีละชั้น ----------
    private record Pending(String arena, ServerLevel level, List<Map.Entry<BlockPos, BlockState>> items, Map<BlockPos, CompoundTag> be, int[] idx) {
        Pending(String arena, ServerLevel level, List<Map.Entry<BlockPos, BlockState>> items, Map<BlockPos, CompoundTag> be) {
            this(arena, level, items, be, new int[]{0});
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            int per = Math.max(40, p.items().size() / 45);
            int end = Math.min(p.items().size(), p.idx()[0] + per);
            for (int i = p.idx()[0]; i < end; i++) {
                Map.Entry<BlockPos, BlockState> en = p.items().get(i);
                BlockPos pos = en.getKey();
                p.level().setBlock(pos, en.getValue(), Block.UPDATE_ALL);
                CompoundTag tag = p.be().get(pos);
                if (tag != null) {
                    BlockEntity be = p.level().getBlockEntity(pos);
                    if (be != null) {
                        CompoundTag t = tag.copy();
                        t.putInt("x", pos.getX()); t.putInt("y", pos.getY()); t.putInt("z", pos.getZ());
                        be.load(t);
                        be.setChanged();
                    }
                }
                if (p.level().random.nextInt(6) == 0)
                    p.level().sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0.02);
            }
            if (p.idx()[0] < end && p.level().getGameTime() % 3 == 0) {
                BlockPos s = p.items().get(end - 1).getKey();
                p.level().playSound(null, s, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6f, 0.7f + p.level().random.nextFloat() * 0.4f);
            }
            p.idx()[0] = end;
            if (end >= p.items().size()) {
                it.remove();
                if (!p.items().isEmpty())
                    p.level().playSound(null, p.items().get(0).getKey(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8f, 1.4f);
            }
        }
    }

    // ---------- กันทุบ / กันระเบิด ----------
    private static boolean dirtyCache = true;
    private static final Map<ResourceKey<Level>, Set<Long>> CACHE = new HashMap<>();

    public static boolean isProtected(Level level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null) return false;
        if (dirtyCache) {
            CACHE.clear();
            for (Placed p : Data.get(server).placed.values()) {
                Set<Long> set = CACHE.computeIfAbsent(p.dim, k -> new HashSet<>());
                for (Saved s : p.saved) set.add(s.pos);
            }
            dirtyCache = false;
        }
        Set<Long> set = CACHE.get(level.dimension());
        return set != null && set.contains(pos.asLong());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level level) || level.isClientSide) return;
        if (!isProtected(level, e.getPos())) return;
        if (e.getPlayer() != null && e.getPlayer().isCreative() && e.getPlayer().hasPermissions(2)) return;
        e.setCanceled(true);
        if (e.getPlayer() instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.literal("§c✖ §fสิ่งปลูกสร้างของสนามทุบไม่ได้"), true);
    }

    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate e) {
        if (e.getLevel().isClientSide) return;
        e.getAffectedBlocks().removeIf(p -> isProtected(e.getLevel(), p));
    }

    @SubscribeEvent
    public static void onPiston(net.minecraftforge.event.level.PistonEvent.Pre e) {
        if (!(e.getLevel() instanceof Level level) || level.isClientSide) return;
        BlockPos front = e.getFaceOffsetPos();
        if (isProtected(level, front) || isProtected(level, front.relative(e.getDirection()))) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent e) {
        PENDING.clear();
        CACHE.clear();
        dirtyCache = true;
    }

    // ---------- ตัวช่วยสร้าง ----------
    static final class Gen {
        final ServerLevel level;
        final AABB box;
        final int cx, cz, r, minY, maxY;
        final Random rnd;
        final Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        final Map<BlockPos, CompoundTag> be = new HashMap<>();
        private final Map<Long, Integer> surf = new HashMap<>();

        Gen(ServerLevel level, AABB box, long seed) {
            this.level = level;
            this.box = box;
            cx = Mth.floor((box.minX + box.maxX) / 2);
            cz = Mth.floor((box.minZ + box.maxZ) / 2);
            r = Math.max(3, (int) Math.min(box.maxX - box.minX, box.maxZ - box.minZ) / 2 - 1);
            minY = (int) box.minY;
            maxY = (int) box.maxY;
            rnd = new Random(seed);
        }

        boolean inside(int x, int z) {
            return x > box.minX && x < box.maxX - 1 && z > box.minZ && z < box.maxZ - 1;
        }

        int surface(int x, int z) {
            return surf.computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), k -> {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                return Mth.clamp(y, minY + 1, maxY - 1);
            });
        }

        void set(int x, int dy, int z, BlockState s) {
            if (!inside(x, z)) return;
            int y = surface(x, z) + dy;
            if (y >= maxY || y < minY) return;
            out.put(new BlockPos(x, y, z), s);
        }

        void col(int x, int z, int from, int h, BlockState s) {
            for (int y = from; y < from + h; y++) set(x, y, z, s);
        }

        int px(double ang, double d) { return cx + (int) Math.round(Math.cos(ang) * d); }
        int pz(double ang, double d) { return cz + (int) Math.round(Math.sin(ang) * d); }
        <T> T pick(T[] a) { return a[rnd.nextInt(a.length)]; }
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    // ---------- พรีเซ็ต 1: ซากปรักหักพัง ----------
    private static void ruins(Gen g) {
        BlockState[] bricks = {b(Blocks.STONE_BRICKS), b(Blocks.STONE_BRICKS), b(Blocks.CRACKED_STONE_BRICKS), b(Blocks.MOSSY_STONE_BRICKS)};
        BlockState[] rubble = {b(Blocks.COBBLESTONE), b(Blocks.MOSSY_COBBLESTONE), b(Blocks.STONE_BRICK_SLAB), b(Blocks.ANDESITE), b(Blocks.STONE_BRICK_STAIRS), b(Blocks.CRACKED_STONE_BRICKS)};
        int n = 6 + g.r / 4;
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2 / n + g.rnd.nextDouble() * 0.4;
            double d = g.r * (0.45 + g.rnd.nextDouble() * 0.35);
            int x = g.px(ang, d), z = g.pz(ang, d);
            int h = 2 + g.rnd.nextInt(5);
            int size = g.r >= 12 && g.rnd.nextBoolean() ? 2 : 1;
            for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++) {
                int hh = h - (g.rnd.nextInt(3) == 0 ? 1 : 0);
                for (int y = 0; y < hh; y++) g.set(x + dx, y, z + dz, g.pick(bricks));
                g.set(x + dx, hh, z + dz, g.rnd.nextBoolean() ? b(Blocks.CHISELED_STONE_BRICKS) : b(Blocks.STONE_BRICK_SLAB));
            }
        }
        int walls = 4 + g.r / 6;
        for (int i = 0; i < walls; i++) {
            double ang = g.rnd.nextDouble() * Math.PI * 2;
            double d = g.r * (0.25 + g.rnd.nextDouble() * 0.45);
            int x0 = g.px(ang, d), z0 = g.pz(ang, d);
            double tx = -Math.sin(ang), tz = Math.cos(ang);
            int len = 3 + g.rnd.nextInt(4);
            for (int k = 0; k < len; k++) {
                int x = x0 + (int) Math.round(tx * k), z = z0 + (int) Math.round(tz * k);
                if (Math.hypot(x - g.cx, z - g.cz) < 3) continue;
                int hh = 1 + g.rnd.nextInt(3);
                for (int y = 0; y < hh; y++) g.set(x, y, z, g.pick(bricks));
                if (g.rnd.nextInt(3) == 0) g.set(x, hh, z, b(Blocks.STONE_BRICK_WALL));
            }
        }
        for (int i = 0; i < 10 + g.r; i++) {
            double ang = g.rnd.nextDouble() * Math.PI * 2, d = 3 + g.rnd.nextDouble() * (g.r * 0.85 - 3);
            g.set(g.px(ang, d), 0, g.pz(ang, d), g.pick(rubble));
        }
    }

    // ---------- พรีเซ็ต 2: ป้อมปราการ ----------
    private static void fortress(Gen g) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            if (dx * dx + dz * dz <= 10) g.set(g.cx + dx, 0, g.cz + dz, (dx + dz) % 2 == 0 ? b(Blocks.POLISHED_DEEPSLATE) : b(Blocks.DEEPSLATE_TILES));
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            g.set(g.cx + sx * 2, 1, g.cz + sz * 2, b(Blocks.DEEPSLATE_TILE_WALL));
            g.set(g.cx + sx * 2, 2, g.cz + sz * 2, b(Blocks.LANTERN));
        }
        for (int q = 0; q < 4; q++) {
            double ang = Math.PI / 4 + q * Math.PI / 2;
            double d = g.r * 0.5;
            int x0 = g.px(ang, d), z0 = g.pz(ang, d);
            int sx = (int) -Math.signum(Math.cos(ang)), sz = (int) -Math.signum(Math.sin(ang));
            int arm = Math.max(3, g.r / 4);
            for (int k = 0; k < arm; k++) {
                g.col(x0 + sx * k, z0, 0, 2, b(Blocks.DEEPSLATE_BRICKS));
                g.set(x0 + sx * k, 2, z0, b(Blocks.DEEPSLATE_BRICK_SLAB));
                g.col(x0, z0 + sz * k, 0, 2, b(Blocks.DEEPSLATE_BRICKS));
                g.set(x0, 2, z0 + sz * k, b(Blocks.DEEPSLATE_BRICK_SLAB));
            }
            g.col(x0, z0, 0, 3, b(Blocks.POLISHED_DEEPSLATE));
            g.set(x0, 3, z0, b(Blocks.LANTERN));
        }
        int segs = 8;
        for (int q = 0; q < segs; q++) {
            double ang = q * Math.PI * 2 / segs + Math.PI / segs;
            double d = g.r * 0.8;
            int x0 = g.px(ang, d), z0 = g.pz(ang, d);
            double tx = -Math.sin(ang), tz = Math.cos(ang);
            for (int k = -2; k <= 1; k++) {
                int x = x0 + (int) Math.round(tx * k), z = z0 + (int) Math.round(tz * k);
                g.set(x, 0, z, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
                g.set(x, 1, z, b(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
            }
        }
    }

    // ---------- พรีเซ็ต 3: สวนคริสตัล ----------
    private static void crystal(Gen g) {
        for (int y = 0; y < 7; y++) {
            double rad = 1.6 * (1 - y / 7.0) + 0.4;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                if (dx * dx + dz * dz <= rad * rad) g.set(g.cx + dx, y, g.cz + dz, b(Blocks.AMETHYST_BLOCK));
        }
        g.set(g.cx, 7, g.cz, b(Blocks.END_ROD));
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double dd = Math.sqrt(dx * dx + dz * dz);
            if (dd >= 2.2 && dd < 3.2) g.set(g.cx + dx, 0, g.cz + dz, b(Blocks.CALCITE));
        }
        int n = 8 + g.r / 3;
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2 / n + g.rnd.nextDouble() * 0.5;
            double d = g.r * (0.3 + g.rnd.nextDouble() * 0.55);
            int x = g.px(ang, d), z = g.pz(ang, d);
            int h = 2 + g.rnd.nextInt(4);
            g.set(x, 0, z, b(Blocks.CALCITE));
            int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] a : around) if (g.rnd.nextFloat() < 0.6f) g.set(x + a[0], 0, z + a[1], b(Blocks.SMOOTH_BASALT));
            g.col(x, z, 1, h, b(Blocks.AMETHYST_BLOCK));
            g.set(x, h + 1, z, b(Blocks.AMETHYST_CLUSTER));
            if (g.rnd.nextBoolean()) {
                int[] a = around[g.rnd.nextInt(4)];
                g.col(x + a[0], z + a[1], 1, Math.max(1, h - 2), b(Blocks.AMETHYST_BLOCK));
                g.set(x + a[0], Math.max(1, h - 2) + 1, z + a[1], b(Blocks.LARGE_AMETHYST_BUD));
            }
        }
        for (int i = 0; i < 6 + g.r / 2; i++) {
            double ang = g.rnd.nextDouble() * Math.PI * 2, d = 4 + g.rnd.nextDouble() * (g.r * 0.8 - 4);
            g.set(g.px(ang, d), 0, g.pz(ang, d), g.rnd.nextBoolean() ? b(Blocks.TINTED_GLASS) : b(Blocks.PURPUR_BLOCK));
        }
    }

    // ---------- พรีเซ็ต 4: ไซเบอร์ ----------
    private static void cyber(Gen g) {
        int crates = 5 + g.r / 4;
        for (int i = 0; i < crates; i++) {
            double ang = i * Math.PI * 2 / crates + g.rnd.nextDouble() * 0.6;
            double d = g.r * (0.3 + g.rnd.nextDouble() * 0.45);
            int x = g.px(ang, d), z = g.pz(ang, d);
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                g.set(x + dx, 0, z + dz, b(Blocks.BLACK_CONCRETE));
                g.set(x + dx, 1, z + dz, (dx + dz == 1 && g.rnd.nextBoolean()) ? b(Blocks.SEA_LANTERN) : b(Blocks.GRAY_CONCRETE));
            }
        }
        for (int q = 0; q < 4; q++) {
            double ang = q * Math.PI / 2;
            double d = g.r * 0.55;
            int x0 = g.px(ang, d), z0 = g.pz(ang, d);
            double tx = -Math.sin(ang), tz = Math.cos(ang);
            for (int k = -2; k <= 2; k++) {
                int x = x0 + (int) Math.round(tx * k), z = z0 + (int) Math.round(tz * k);
                g.set(x, 0, z, b(Blocks.IRON_BLOCK));
                boolean end = Math.abs(k) == 2;
                g.col(x, z, 1, 2, end ? b(Blocks.IRON_BLOCK) : b(Blocks.CYAN_STAINED_GLASS));
                if (end) g.set(x, 3, z, b(Blocks.SEA_LANTERN));
            }
        }
        for (int q = 0; q < 4; q++) {
            double ang = Math.PI / 4 + q * Math.PI / 2, d = g.r * 0.85;
            int x = g.px(ang, d), z = g.pz(ang, d);
            g.col(x, z, 0, 4, b(Blocks.BLACK_CONCRETE));
            g.set(x, 4, z, b(Blocks.SEA_LANTERN));
            g.set(x, 5, z, b(Blocks.END_ROD));
        }
        for (int a = 0; a < 24; a++) {
            double ang = a * Math.PI * 2 / 24;
            g.set(g.px(ang, 3), 0, g.pz(ang, 3), a % 4 == 0 ? b(Blocks.SEA_LANTERN) : b(Blocks.LIGHT_GRAY_CONCRETE));
        }
    }

    // ---------- พรีเซ็ตจากไฟล์ ----------
    private static String fromFile(Gen g, Path file) throws Exception {
        if (!Files.exists(file)) return "ไม่พบไฟล์ " + file.getFileName();
        CompoundTag root = NbtIo.readCompressed(file.toFile());
        HolderLookup<Block> blocks = g.level.holderLookup(Registries.BLOCK);
        int[] size = new int[3];
        List<Object[]> list = new ArrayList<>(); // {x,y,z,state,beTag}
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".nbt")) {
            ListTag sz = root.getList("size", Tag.TAG_INT);
            for (int i = 0; i < 3; i++) size[i] = sz.getInt(i);
            ListTag paletteTag = root.contains("palette") ? root.getList("palette", Tag.TAG_COMPOUND)
                    : root.getList("palettes", Tag.TAG_LIST).getList(0);
            List<BlockState> palette = new ArrayList<>();
            for (int i = 0; i < paletteTag.size(); i++) palette.add(NbtUtils.readBlockState(blocks, paletteTag.getCompound(i)));
            ListTag bl = root.getList("blocks", Tag.TAG_COMPOUND);
            for (int i = 0; i < bl.size(); i++) {
                CompoundTag t = bl.getCompound(i);
                ListTag pos = t.getList("pos", Tag.TAG_INT);
                int si = t.getInt("state");
                if (si < 0 || si >= palette.size()) continue;
                list.add(new Object[]{pos.getInt(0), pos.getInt(1), pos.getInt(2), palette.get(si), t.contains("nbt") ? t.getCompound("nbt") : null});
            }
        } else {
            CompoundTag s = root.contains("Schematic") ? root.getCompound("Schematic") : root;
            size[0] = s.getShort("Width") & 0xFFFF; size[1] = s.getShort("Height") & 0xFFFF; size[2] = s.getShort("Length") & 0xFFFF;
            CompoundTag blocksTag = s.contains("Blocks") ? s.getCompound("Blocks") : s;
            CompoundTag pal = blocksTag.getCompound("Palette");
            byte[] data = blocksTag.contains("Data") ? blocksTag.getByteArray("Data") : blocksTag.getByteArray("BlockData");
            Map<Integer, BlockState> palette = new HashMap<>();
            for (String key : pal.getAllKeys()) {
                try { palette.put(pal.getInt(key), BlockStateParser.parseForBlock(blocks, key, false).blockState()); }
                catch (Exception ex) { palette.put(pal.getInt(key), Blocks.AIR.defaultBlockState()); }
            }
            Map<Long, CompoundTag> bes = new HashMap<>();
            ListTag beList = blocksTag.getList("BlockEntities", Tag.TAG_COMPOUND);
            for (int i = 0; i < beList.size(); i++) {
                CompoundTag t = beList.getCompound(i);
                int[] p = t.getIntArray("Pos");
                if (p.length < 3) continue;
                CompoundTag d = t.contains("Data") ? t.getCompound("Data").copy() : t.copy();
                d.remove("Pos");
                if (!d.contains("id") && t.contains("Id")) d.putString("id", t.getString("Id"));
                bes.put(BlockPos.asLong(p[0], p[1], p[2]), d);
            }
            int idx = 0, i = 0, w = size[0], l = size[2];
            while (i < data.length) {
                int value = 0, shift = 0, b;
                do { b = data[i++]; value |= (b & 0x7F) << shift; shift += 7; } while ((b & 0x80) != 0 && i < data.length);
                int y = idx / (w * l), z = (idx % (w * l)) / w, x = idx % w;
                BlockState st = palette.getOrDefault(value, Blocks.AIR.defaultBlockState());
                list.add(new Object[]{x, y, z, st, bes.get(BlockPos.asLong(x, y, z))});
                idx++;
            }
        }
        if ((long) size[0] * size[1] * size[2] <= 0) return "ไฟล์พรีเซ็ตเสียหรือว่างเปล่า";
        int groundY = g.surface(g.cx, g.cz);
        int ox = g.cx - size[0] / 2, oz = g.cz - size[2] / 2;
        for (Object[] o : list) {
            BlockState st = (BlockState) o[3];
            if (st.isAir() || st.is(Blocks.STRUCTURE_VOID)) continue;
            int x = ox + (int) o[0], y = groundY + (int) o[1], z = oz + (int) o[2];
            if (!g.inside(x, z) || y < g.minY || y >= g.maxY) continue;
            BlockPos pos = new BlockPos(x, y, z);
            g.out.put(pos, st);
            if (o[4] != null) g.be.put(pos, (CompoundTag) o[4]);
        }
        return null;
    }

    // ---------- ข้อมูลที่บันทึก ----------
    record Saved(long pos, CompoundTag state, @Nullable CompoundTag be) {}

    static final class Placed {
        final ResourceKey<Level> dim;
        final String preset;
        final List<Saved> saved = new ArrayList<>();
        Placed(ResourceKey<Level> dim, String preset) { this.dim = dim; this.preset = preset; }
    }

    static final class Data extends SavedData {
        final Map<String, Placed> placed = new LinkedHashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "isekaistatus_arena_structures");
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag l = new ListTag();
            placed.forEach((name, p) -> {
                CompoundTag t = new CompoundTag();
                t.putString("name", name);
                t.putString("dim", p.dim.location().toString());
                t.putString("preset", p.preset);
                ListTag sl = new ListTag();
                for (Saved s : p.saved) {
                    CompoundTag e = new CompoundTag();
                    e.putLong("p", s.pos);
                    e.put("s", s.state);
                    if (s.be != null) e.put("b", s.be);
                    sl.add(e);
                }
                t.put("blocks", sl);
                l.add(t);
            });
            tag.put("placed", l);
            return tag;
        }

        static Data load(CompoundTag tag) {
            Data d = new Data();
            ListTag l = tag.getList("placed", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                CompoundTag t = l.getCompound(i);
                ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
                if (dim == null) continue;
                Placed p = new Placed(ResourceKey.create(Registries.DIMENSION, dim), t.getString("preset"));
                ListTag sl = t.getList("blocks", Tag.TAG_COMPOUND);
                for (int j = 0; j < sl.size(); j++) {
                    CompoundTag e = sl.getCompound(j);
                    p.saved.add(new Saved(e.getLong("p"), e.getCompound("s"), e.contains("b") ? e.getCompound("b") : null));
                }
                d.placed.put(t.getString("name"), p);
            }
            return d;
        }
    }

    private ArenaStructures() {}
}
