package com.example.isekaistatus.arena;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ArenaPlayersS2CPacket;
import com.example.isekaistatus.network.ModMessages;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * สนามประลอง: ผู้เล่นที่ยืนอยู่ในโซน จะมีโฮโลแกรมหลอดเลือดลอยเหนือหัวให้ทุกคนเห็น
 * เซิร์ฟเวอร์เป็นคนตัดสินว่าใครอยู่ในสนาม แล้วส่งรายชื่อ (UUID + เลเวล) ให้ทุก client
 *
 * คำสั่ง (OP):
 *   /arena create <ชื่อ> <มุม1> <มุม2>
 *   /arena here <ชื่อ> <รัศมี> [ความสูง]
 *   /arena remove <ชื่อ>
 *   /arena list
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class ArenaServer {
    private static Map<UUID, String> inArena = new HashMap<>();
    private static ArenaPlayersS2CPacket lastPacket = new ArenaPlayersS2CPacket(new ArrayList<>());
    private static String lastKey = "";
    private static int tick = 0;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++tick % 5 != 0) return;
        MinecraftServer server = event.getServer();
        ArenaData data = ArenaData.get(server);

        Map<UUID, String> now = new HashMap<>();
        Map<String, List<ArenaPlayersS2CPacket.Fighter>> fighters = new LinkedHashMap<>();
        for (ArenaData.Arena a : data.all()) fighters.put(a.name(), new ArrayList<>());
        if (!data.all().isEmpty()) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.isSpectator()) continue;
                ArenaData.Arena a = data.find(p.level().dimension(), p.position());
                if (a == null) continue;
                now.put(p.getUUID(), a.name());
                fighters.get(a.name()).add(new ArenaPlayersS2CPacket.Fighter(p.getUUID(), p.getScoreboardName(),
                        p.experienceLevel, p.getHealth(), p.getMaxHealth()));
            }
        }

        // แจ้งผู้เล่นตอนเข้า/ออกสนาม
        for (Map.Entry<UUID, String> e : now.entrySet()) {
            if (!e.getValue().equals(inArena.get(e.getKey()))) {
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null) {
                    p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 30, 10));
                    p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(e.getValue()).withStyle(ChatFormatting.GRAY)));
                    p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("⚔ สนามประลอง ⚔").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
                    p.level().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.4f, 1.4f);
                }
            }
        }
        for (UUID id : inArena.keySet()) {
            if (!now.containsKey(id)) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) p.displayClientMessage(Component.literal("ออกจากสนามประลองแล้ว").withStyle(ChatFormatting.GRAY), true);
            }
        }
        inArena = now;

        // ป้ายลอยฟ้าเหนือกลางสนาม (สูงกว่าเพดานสนาม 3 บล็อก)
        List<ArenaPlayersS2CPacket.ArenaView> views = new ArrayList<>();
        StringBuilder key = new StringBuilder();
        for (ArenaData.Arena a : data.all()) {
            List<ArenaPlayersS2CPacket.Fighter> f = fighters.get(a.name());
            if (f.isEmpty()) continue;
            var b = a.box();
            float width = (float) Math.max(b.maxX - b.minX, b.maxZ - b.minZ);
            views.add(new ArenaPlayersS2CPacket.ArenaView(a.name(), a.dimension().location().toString(),
                    (b.minX + b.maxX) / 2, b.maxY + 3, (b.minZ + b.maxZ) / 2, width, f));
            key.append(a.name());
            for (ArenaPlayersS2CPacket.Fighter x : f) key.append(x.id()).append(Math.round(x.health() * 2)).append(x.level());
        }

        String k = key.toString();
        if (!k.equals(lastKey) || tick % 40 == 0) {
            lastKey = k;
            lastPacket = new ArenaPlayersS2CPacket(views);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) ModMessages.sendToPlayer(lastPacket, p);
        }
    }

    private static final Map<String, Long> LAST_EFFECT = new HashMap<>();

    /** เล่นเอฟเฟกต์ Effekseer กลางสนาม ผ่านคำสั่ง /spawnaaaparticle (ไม่ต้องคอมไพล์กับ AAA Particles) */
    private static void playEffects(MinecraftServer server, ArenaData data, Map<String, List<ArenaPlayersS2CPacket.Fighter>> fighters) {
        if (!com.example.isekaistatus.config.IsekaiConfig.ARENA_EFFECT_ENABLED.get()) return;
        if (server.getCommands().getDispatcher().getRoot().getChild("spawnaaaparticle") == null) return;
        long now = System.currentTimeMillis();
        long interval = (long) (com.example.isekaistatus.config.IsekaiConfig.ARENA_EFFECT_INTERVAL.get() * 1000);
        for (ArenaData.Arena a : data.all()) {
            if (fighters.get(a.name()).isEmpty()) {
                LAST_EFFECT.remove(a.name());
                continue;
            }
            Long last = LAST_EFFECT.get(a.name());
            if (last != null && now - last < interval) continue;
            LAST_EFFECT.put(a.name(), now);
            net.minecraft.server.level.ServerLevel level = server.getLevel(a.dimension());
            if (level == null) continue;
            var b = a.box();
            int cx = (int) Math.floor((b.minX + b.maxX) / 2), cz = (int) Math.floor((b.minZ + b.maxZ) / 2);
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
            double y = net.minecraft.util.Mth.clamp(ground, b.minY, b.maxY - 1);
            float width = (float) Math.min(b.maxX - b.minX, b.maxZ - b.minZ);
            float scale = net.minecraft.util.Mth.clamp(width / 14f, 0.6f, 3f);
            var src = server.createCommandSourceStack().withLevel(level)
                    .withPosition(new net.minecraft.world.phys.Vec3(cx + 0.5, y + 0.02, cz + 0.5))
                    .withRotation(net.minecraft.world.phys.Vec2.ZERO).withPermission(4).withSuppressedOutput();
            String effect = com.example.isekaistatus.config.IsekaiConfig.ARENA_EFFECT.get().replace("\"", "");
            server.getCommands().performPrefixedCommand(src, "spawnaaaparticle \"" + effect + "\" " + String.format(java.util.Locale.ROOT, "%.2f", scale));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ModMessages.sendToPlayer(lastPacket, p);
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("arena")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("from", BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                                            String name = StringArgumentType.getString(ctx, "name");
                                            BlockPos a = BlockPosArgument.getLoadedBlockPos(ctx, "from");
                                            BlockPos b = BlockPosArgument.getLoadedBlockPos(ctx, "to");
                                            return create(ctx.getSource(), name, a, b);
                                        })))))
                .then(Commands.literal("here")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("radius", IntegerArgumentType.integer(2, 256))
                                        .executes(ctx -> here(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                                IntegerArgumentType.getInteger(ctx, "radius"), 16))
                                        .then(Commands.argument("height", IntegerArgumentType.integer(2, 384))
                                                .executes(ctx -> here(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                                        IntegerArgumentType.getInteger(ctx, "radius"), IntegerArgumentType.getInteger(ctx, "height")))))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        ArenaData.get(ctx.getSource().getServer()).all().stream().map(ArenaData.Arena::name), b))
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    boolean ok = ArenaData.get(ctx.getSource().getServer()).remove(name);
                                    ctx.getSource().sendSuccess(() -> Component.literal(ok ? "ลบสนาม " + name + " แล้ว" : "ไม่พบสนามชื่อ " + name), true);
                                    return ok ? 1 : 0;
                                })))
                .then(Commands.literal("structure")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        ArenaData.get(ctx.getSource().getServer()).all().stream().map(ArenaData.Arena::name), b))
                                .then(Commands.argument("preset", StringArgumentType.greedyString())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                                                java.util.stream.Stream.of("none"), ArenaStructures.presets().stream().map(ArenaStructures.Preset::id)), b))
                                        .executes(ctx -> {
                                            String msg = ArenaStructures.place(ctx.getSource().getServer(),
                                                    StringArgumentType.getString(ctx, "name"), StringArgumentType.getString(ctx, "preset").trim());
                                            ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("list").executes(ctx -> {
                    var all = ArenaData.get(ctx.getSource().getServer()).all();
                    if (all.isEmpty()) {
                        ctx.getSource().sendSuccess(() -> Component.literal("ยังไม่มีสนามประลอง"), false);
                    }
                    for (ArenaData.Arena a : all) {
                        String line = String.format("§6%s §7(%s) §f%d %d %d → %d %d %d", a.name(), a.dimension().location().getPath(),
                                (int) a.box().minX, (int) a.box().minY, (int) a.box().minZ,
                                (int) a.box().maxX - 1, (int) a.box().maxY - 1, (int) a.box().maxZ - 1);
                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return all.size();
                })));
    }

    private static int create(CommandSourceStack src, String name, BlockPos a, BlockPos b) {
        ArenaData.get(src.getServer()).put(name, src.getLevel().dimension(), a, b);
        src.sendSuccess(() -> Component.literal("§aสร้างสนามประลอง §6" + name + " §aแล้ว"), true);
        return 1;
    }

    private static int here(CommandSourceStack src, String name, int radius, int height) {
        BlockPos c = BlockPos.containing(src.getPosition());
        return create(src, name, c.offset(-radius, -2, -radius), c.offset(radius, height, radius));
    }

    private ArenaServer() {}
}
