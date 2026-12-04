package com.example.isekaistatus.hologram;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

/**
 * ไฟล์รูปลักษณ์ที่ "แช่แข็ง" ไว้ของโฮโลแกรม (สกิน .png / avatar Figura) เก็บในโลก world/isekai_holo/
 * + ระบบสะกิดเทพ (คนที่ไม่ใช่ OP กดโฮโล) พร้อมกันสแปม
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class HoloAssets {
    public static final int KIND_SKIN = 0, KIND_FIGURA = 1, KIND_CLEAR = 2;
    public static final int CHUNK = 30_000, MAX_SKIN = 4 * 1024 * 1024, MAX_FIG = 3 * 1024 * 1024;

    private static final class Upload { int kind, total, next; boolean slim; BlockPos pos; final ByteArrayOutputStream buf = new ByteArrayOutputStream(); }
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final Map<String, Long> REQ_COOLDOWN = new HashMap<>();

    public static Path dir(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("isekai_holo"); }

    public static boolean validKey(String k) { return k != null && k.matches("[a-f0-9]{40}\\.(png|fig)"); }

    // ---------------- upload ----------------
    public static void upload(ServerPlayer p, BlockPos pos, int kind, boolean slim, int index, int total, byte[] data) {
        if (!p.hasPermissions(2)) return;
        if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64 * 64) return;
        if (!(p.level().getBlockEntity(pos) instanceof HologramBlockEntity be)) return;
        if (kind == KIND_CLEAR) {
            be.skinKey = ""; be.figKey = ""; be.sync();
            p.displayClientMessage(Component.literal("§b✦ §fล้างรูปลักษณ์ที่บันทึกไว้แล้ว (กลับไปใช้สกินปัจจุบัน)"), true);
            return;
        }
        int max = kind == KIND_SKIN ? MAX_SKIN : MAX_FIG;
        if (total < 1 || total > max / CHUNK + 1 || data.length > CHUNK) return;
        Upload up = UPLOADS.get(p.getUUID());
        if (index == 0) {
            up = new Upload(); up.kind = kind; up.total = total; up.slim = slim; up.pos = pos;
            UPLOADS.put(p.getUUID(), up);
        }
        if (up == null || index != up.next || total != up.total || up.kind != kind || !up.pos.equals(pos)) { UPLOADS.remove(p.getUUID()); return; }
        up.buf.write(data, 0, data.length);
        up.next++;
        if (up.buf.size() > max) { UPLOADS.remove(p.getUUID()); p.displayClientMessage(Component.literal("§c✖ §fไฟล์ใหญ่เกินไป"), true); return; }
        if (up.next < up.total) return;
        UPLOADS.remove(p.getUUID());
        byte[] bytes = up.buf.toByteArray();
        if (kind == KIND_SKIN && (bytes.length < 8 || (bytes[0] & 0xFF) != 0x89 || bytes[1] != 'P')) {
            p.displayClientMessage(Component.literal("§c✖ §fไฟล์สกินต้องเป็น .png"), true); return;
        }
        String key = sha1(bytes) + (kind == KIND_SKIN ? ".png" : ".fig");
        try {
            Files.createDirectories(dir(p.server));
            Path f = dir(p.server).resolve(key);
            if (!Files.exists(f)) Files.write(f, bytes);
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.error("[Hologram] save asset failed", e);
            p.displayClientMessage(Component.literal("§c✖ §fบันทึกไฟล์ไม่สำเร็จ"), true);
            return;
        }
        if (kind == KIND_SKIN) { be.skinKey = key; be.slim = up.slim; }
        else be.figKey = key;
        be.sync();
        p.displayClientMessage(Component.literal(kind == KIND_SKIN ? "§b✦ §fบันทึกสกินให้โฮโลแล้ว" : "§b✦ §fบันทึก avatar Figura ให้โฮโลแล้ว"), true);
    }

    // ---------------- download ----------------
    public static void request(ServerPlayer p, String key) {
        if (!validKey(key)) return;
        String ck = p.getUUID() + key;
        long now = System.currentTimeMillis();
        Long last = REQ_COOLDOWN.get(ck);
        if (last != null && now - last < 10_000) return;
        REQ_COOLDOWN.put(ck, now);
        try {
            Path f = dir(p.server).resolve(key);
            byte[] data = Files.exists(f) ? Files.readAllBytes(f) : new byte[0];
            int total = Math.max(1, (data.length + CHUNK - 1) / CHUNK);
            for (int i = 0; i < total; i++) {
                int from = i * CHUNK, to = Math.min(data.length, from + CHUNK);
                ModMessages.sendToPlayer(new HoloAssetDataS2CPacket(key, i, total, Arrays.copyOfRange(data, from, to)), p);
            }
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.warn("[Hologram] read asset failed {}", key);
        }
    }

    private static String sha1(byte[] b) {
        try {
            StringBuilder sb = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-1").digest(b)) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { return UUID.randomUUID().toString().replace("-", "") + "00000000"; }
    }

    // ---------------- สะกิดเทพ ----------------
    private static final long POKER_CD = 5_000, OWNER_CD = 10_000;
    private static final Map<UUID, Long> POKER_LAST = new HashMap<>();
    private static final Map<UUID, Long> OWNER_LAST = new HashMap<>();
    private static final Map<UUID, LinkedHashSet<String>> OWNER_PENDING = new HashMap<>();

    public static void poke(ServerPlayer poker, HologramBlockEntity be) {
        long now = System.currentTimeMillis();
        Long last = POKER_LAST.get(poker.getUUID());
        if (last != null && now - last < POKER_CD) {
            poker.displayClientMessage(Component.literal("§7เทพยังไม่ว่าง… รออีก " + ((POKER_CD - (now - last)) / 1000 + 1) + " วินาที"), true);
            return;
        }
        POKER_LAST.put(poker.getUUID(), now);
        poker.displayClientMessage(Component.literal("§d✦ §fท่านได้สะกิดเทพแล้ว §d✦"), true);
        poker.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.4f);

        var gp = be.profile();
        if (gp == null || gp.getId() == null) return;
        ServerPlayer owner = poker.server.getPlayerList().getPlayer(gp.getId());
        if (owner == null || owner == poker) return;
        OWNER_PENDING.computeIfAbsent(owner.getUUID(), k -> new LinkedHashSet<>()).add(poker.getGameProfile().getName());
        Long ol = OWNER_LAST.get(owner.getUUID());
        if (ol == null || now - ol >= OWNER_CD) flush(owner, now);
    }

    private static void flush(ServerPlayer owner, long now) {
        LinkedHashSet<String> names = OWNER_PENDING.remove(owner.getUUID());
        if (names == null || names.isEmpty()) return;
        OWNER_LAST.put(owner.getUUID(), now);
        String sub = names.size() == 1 ? "§f" + names.iterator().next() + " §7กำลังสะกิดคุณ"
                : "§fมี " + names.size() + " คน §7กำลังสะกิดคุณ";
        owner.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
        owner.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§d✦")));
        owner.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
        owner.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || OWNER_PENDING.isEmpty() || e.getServer().getTickCount() % 10 != 0) return;
        long now = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(OWNER_PENDING.keySet())) {
            Long ol = OWNER_LAST.get(id);
            if (ol != null && now - ol < OWNER_CD) continue;
            ServerPlayer o = e.getServer().getPlayerList().getPlayer(id);
            if (o == null) OWNER_PENDING.remove(id);
            else flush(o, now);
        }
        if (POKER_LAST.size() > 500) POKER_LAST.entrySet().removeIf(en -> now - en.getValue() > POKER_CD);
        if (REQ_COOLDOWN.size() > 2000) REQ_COOLDOWN.clear();
    }

    private HoloAssets() {}
}
