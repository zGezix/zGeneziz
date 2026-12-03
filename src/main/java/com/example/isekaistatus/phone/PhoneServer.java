package com.example.isekaistatus.phone;

import com.example.isekaistatus.arena.ArenaData;
import com.example.isekaistatus.grok.VoiceCommandService;
import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.network.PhoneDataS2CPacket;
import com.example.isekaistatus.spawn.CrystalType;
import com.example.isekaistatus.spawn.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** ฝั่งเซิร์ฟเวอร์ของโทรศัพท์: รับคำสั่งจากแอป ตรวจสิทธิ์ แล้วทำงานแทนการพิมพ์คำสั่ง */
public final class PhoneServer {
    private record Corners(ResourceKey<Level> dim, BlockPos a, BlockPos b) {}

    private static final Map<UUID, Corners> CORNERS = new HashMap<>();

    public static void setCorner(ServerPlayer p, BlockPos pos) {
        Corners c = CORNERS.get(p.getUUID());
        boolean first = c == null || c.b() != null || !c.dim().equals(p.level().dimension());
        Corners n = first ? new Corners(p.level().dimension(), pos.immutable(), null) : new Corners(c.dim(), c.a(), pos.immutable());
        CORNERS.put(p.getUUID(), n);
        p.serverLevel().sendParticles(first ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.3, 0.2, 0.3, 0.01);
        p.level().playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, first ? 1.2f : 1.6f);
        p.displayClientMessage(Component.literal((first ? "§aมุม 1" : "§bมุม 2") + "§f: " + fmt(pos)
                + (first ? " §7(คลิกบล็อกอีกครั้งเพื่อเลือกมุม 2)" : " §7(เปิดโทรศัพท์ > สนามประลอง > สร้างจากมุม)")), true);
    }

    public static void sendData(ServerPlayer p, boolean open) {
        boolean op = p.hasPermissions(2);
        List<String[]> arenas = new ArrayList<>();
        List<PhoneDataS2CPacket.TeamInfo> teams = new ArrayList<>();
        List<String> players = new ArrayList<>();
        List<String[]> presets = new ArrayList<>();
        if (op) {
            for (com.example.isekaistatus.arena.ArenaStructures.Preset pr : com.example.isekaistatus.arena.ArenaStructures.presets())
                presets.add(new String[]{pr.id(), pr.display()});
            for (ArenaData.Arena a : ArenaData.get(p.server).all()) {
                AABB b = a.box();
                arenas.add(new String[]{a.name(), a.dimension().location().getPath() + "  "
                        + (int) b.minX + "," + (int) b.minY + "," + (int) b.minZ + " → "
                        + (int) (b.maxX - 1) + "," + (int) (b.maxY - 1) + "," + (int) (b.maxZ - 1),
                        com.example.isekaistatus.arena.ArenaStructures.display(com.example.isekaistatus.arena.ArenaStructures.current(p.server, a.name()))});
            }
            for (PlayerTeam t : p.getScoreboard().getPlayerTeams()) {
                Integer col = t.getColor().getColor();
                teams.add(new PhoneDataS2CPacket.TeamInfo(t.getName(), col == null ? 0xFFFFFF : col, new ArrayList<>(t.getPlayers())));
            }
            teams.sort((x, y) -> x.name().compareToIgnoreCase(y.name()));
            for (ServerPlayer o : p.server.getPlayerList().getPlayers()) players.add(o.getScoreboardName());
            players.sort(String::compareToIgnoreCase);
        }
        Corners c = CORNERS.get(p.getUUID());
        ModMessages.sendToPlayer(new PhoneDataS2CPacket(open, op, VoiceCommandService.canUse(p), arenas, teams, players,
                c == null ? null : c.a(), c == null ? null : c.b(), presets), p);
    }

    public static void handle(ServerPlayer p, String action, String a, String b, int n1, int n2) {
        if (action.equals("grok")) {
            String text = a.trim();
            if (!text.isEmpty()) VoiceCommandService.handleText(p, text.length() > 200 ? text.substring(0, 200) : text);
            return;
        }
        if (action.equals("refresh")) {
            sendData(p, false);
            return;
        }
        if (!p.hasPermissions(2)) {
            p.displayClientMessage(Component.literal("เฉพาะ OP เท่านั้น").withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerScoreboard sb = p.server.getScoreboard();
        switch (action) {
            case "arena_here" -> {
                String name = clean(a, "arena");
                int r = Mth.clamp(n1, 2, 128), h = Mth.clamp(n2, 2, 256);
                BlockPos c = p.blockPosition();
                ArenaData.get(p.server).put(name, p.level().dimension(), c.offset(-r, -2, -r), c.offset(r, h, r));
                ok(p, "สร้างสนาม " + name + " (รัศมี " + r + ", สูง " + h + ") แล้ว");
                com.example.isekaistatus.core.CrystalBurstEntity.spawn(p);
                if (!b.isEmpty() && !b.equals("none")) ok(p, com.example.isekaistatus.arena.ArenaStructures.place(p.server, name, b));
            }
            case "arena_corners" -> {
                Corners c = CORNERS.get(p.getUUID());
                if (c == null || c.b() == null) {
                    fail(p, "ยังเลือกมุมไม่ครบ — ถือโทรศัพท์แล้วคลิกขวาบล็อก 2 จุด");
                } else {
                    String name = clean(a, "arena");
                    ArenaData.get(p.server).put(name, c.dim(), c.a(), c.b());
                    CORNERS.remove(p.getUUID());
                    ok(p, "สร้างสนาม " + name + " จากมุมที่เลือกแล้ว");
                    com.example.isekaistatus.core.CrystalBurstEntity.spawn(p);
                    if (!b.isEmpty() && !b.equals("none")) ok(p, com.example.isekaistatus.arena.ArenaStructures.place(p.server, name, b));
                }
            }
            case "arena_remove" -> {
                if (ArenaData.get(p.server).remove(a)) ok(p, "ลบสนาม " + a + " แล้ว");
            }
            case "arena_tp" -> {
                for (ArenaData.Arena ar : ArenaData.get(p.server).all()) {
                    if (!ar.name().equals(a)) continue;
                    ServerLevel level = p.server.getLevel(ar.dimension());
                    if (level == null) break;
                    int x = (int) Math.floor((ar.box().minX + ar.box().maxX) / 2), z = (int) Math.floor((ar.box().minZ + ar.box().maxZ) / 2);
                    level.getChunk(x >> 4, z >> 4);
                    int y = Mth.clamp(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), (int) ar.box().minY + 1, (int) ar.box().maxY - 2);
                    p.teleportTo(level, x + 0.5, y, z + 0.5, p.getYRot(), p.getXRot());
                    ok(p, "วาร์ปไปสนาม " + a);
                }
            }
            case "corners_clear" -> CORNERS.remove(p.getUUID());
            case "arena_structure" -> ok(p, com.example.isekaistatus.arena.ArenaStructures.place(p.server, a, b));
            case "core_save" -> {
                ItemStack core = p.getMainHandItem().getItem() instanceof com.example.isekaistatus.core.ArenaCoreItem ? p.getMainHandItem()
                        : p.getOffhandItem().getItem() instanceof com.example.isekaistatus.core.ArenaCoreItem ? p.getOffhandItem() : ItemStack.EMPTY;
                if (core.isEmpty()) { fail(p, "ถือ Arena Core ไว้ในมือก่อน"); return; }
                core.getOrCreateTag().putInt("ArenaRadius", Mth.clamp(n1, 2, 128));
                core.getOrCreateTag().putInt("ArenaHeight", Mth.clamp(n2, 3, 256));
                core.getOrCreateTag().putString("ArenaName", clean(a, ""));
                core.getOrCreateTag().putString("ArenaPreset", b == null ? "none" : b);
                ok(p, "บันทึกค่า Arena Core แล้ว (รัศมี " + Mth.clamp(n1, 2, 128) + ", สูง " + Mth.clamp(n2, 3, 256) + ")");
                return;
            }
            case "core_apply" -> {
                ArenaData data = ArenaData.get(p.server);
                for (ArenaData.Arena ar : data.all()) {
                    if (!ar.name().equals(a)) continue;
                    AABB bx = ar.box();
                    BlockPos c = BlockPos.containing((bx.minX + bx.maxX) / 2, bx.minY + 2, (bx.minZ + bx.maxZ) / 2);
                    int r = Mth.clamp(n1, 2, 128), h = Mth.clamp(n2, 3, 256);
                    data.put(ar.name(), ar.dimension(), c.offset(-r, -2, -r), c.offset(r, h, r));
                    ok(p, "แก้สนาม " + a + " แล้ว (รัศมี " + r + ", สูง " + h + ")");
                    if (b != null && !b.isEmpty() && !b.equals(com.example.isekaistatus.arena.ArenaStructures.current(p.server, a)))
                        ok(p, com.example.isekaistatus.arena.ArenaStructures.place(p.server, a, b));
                    break;
                }
                return;
            }
            case "core_remove" -> {
                if (ArenaData.get(p.server).remove(a)) ok(p, "ลบสนาม " + a + " แล้ว");
                return;
            }
            case "team_create" -> {
                String name = clean(a, "");
                if (name.isEmpty()) fail(p, "ตั้งชื่อทีมก่อน");
                else if (sb.getPlayerTeam(name) != null) fail(p, "มีทีมชื่อนี้แล้ว");
                else {
                    sb.addPlayerTeam(name);
                    ok(p, "สร้างทีม " + name + " แล้ว");
                }
            }
            case "team_remove" -> {
                PlayerTeam t = sb.getPlayerTeam(a);
                if (t != null) {
                    sb.removePlayerTeam(t);
                    ok(p, "ลบทีม " + a + " แล้ว");
                }
            }
            case "team_toggle" -> {
                PlayerTeam t = sb.getPlayerTeam(a);
                if (t != null && !b.isEmpty()) {
                    if (t.equals(sb.getPlayersTeam(b))) sb.removePlayerFromTeam(b, t);
                    else sb.addPlayerToTeam(b, t);
                }
            }
            case "crystal_give" -> {
                ItemStack stack = new ItemStack(ModBlocks.CRYSTAL_ITEMS.get(CrystalType.byId(a)).get());
                if (!p.getInventory().add(stack)) p.drop(stack, false);
                ok(p, "ได้รับคริสตัล " + CrystalType.byId(a).displayName);
            }
            default -> { }
        }
        sendData(p, false);
    }

    private static String clean(String s, String fallback) {
        String c = s == null ? "" : s.trim().replaceAll("[^A-Za-z0-9_\\-\\u0E00-\\u0E7F]", "");
        if (c.length() > 16) c = c.substring(0, 16);
        return c.isEmpty() ? fallback : c;
    }

    private static String fmt(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }

    private static void ok(ServerPlayer p, String msg) {
        p.displayClientMessage(Component.literal("§a✔ §f" + msg), true);
    }

    private static void fail(ServerPlayer p, String msg) {
        p.displayClientMessage(Component.literal("§c✖ §f" + msg), true);
    }

    private PhoneServer() {}
}
