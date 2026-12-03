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

import java.util.HashMap;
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
    private static Map<UUID, Integer> lastSent = new LinkedHashMap<>();
    private static int tick = 0;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++tick % 10 != 0) return;
        MinecraftServer server = event.getServer();
        ArenaData data = ArenaData.get(server);

        Map<UUID, String> now = new HashMap<>();
        Map<UUID, Integer> payload = new LinkedHashMap<>();
        if (!data.all().isEmpty()) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.isSpectator()) continue;
                ArenaData.Arena a = data.find(p.level().dimension(), p.position());
                if (a == null) continue;
                now.put(p.getUUID(), a.name());
                payload.put(p.getUUID(), p.experienceLevel);
            }
        }

        // แจ้งผู้เล่นตอนเข้า/ออกสนาม
        for (Map.Entry<UUID, String> e : now.entrySet()) {
            if (!e.getValue().equals(inArena.get(e.getKey()))) {
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null) {
                    p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 30, 10));
                    p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(e.getValue()).withStyle(ChatFormatting.GRAY)));
                    p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("⚔ สนามประลอง ⚔").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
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

        if (!payload.equals(lastSent) || tick % 40 == 0) {
            lastSent = payload;
            ArenaPlayersS2CPacket packet = new ArenaPlayersS2CPacket(payload);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) ModMessages.sendToPlayer(packet, p);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) ModMessages.sendToPlayer(new ArenaPlayersS2CPacket(lastSent), p);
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
