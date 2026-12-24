package com.example.isekaistatus.cutscene;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ModMessages;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * คัตซีนวิดีโอ: OP สั่งให้ผู้เล่นที่เลือก (คน / ทีม ผ่าน selector) ดูวิดีโอเต็มจอพร้อมกัน
 *  /cutscene play <targets> <ไฟล์หรือ URL>       — กดค้าง ESC เพื่อข้ามได้
 *  /cutscene force <targets> <ไฟล์หรือ URL>      — ข้ามไม่ได้
 *  /cutscene stop <targets>
 * ไฟล์ในเครื่อง: config/isekaistatus/cutscenes/<ชื่อ>.mp4 (ต้องมีในเครื่องผู้เล่นทุกคน) หรือใส่ URL ตรงของไฟล์วิดีโอ
 * ซิงก์: ทุกคนโหลดเสร็จ (หรือครบ 12 วิ) แล้วเซิร์ฟสั่งเริ่มพร้อมกัน
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class CutsceneServer {
    public static final int LOAD = 0, PLAY = 1, STOP = 2;
    public static final int READY = 0, FAIL = 1, DONE = 2;
    private static final int READY_TIMEOUT_TICKS = 20 * 12, WATCH_TIMEOUT_TICKS = 20 * 60 * 15;

    private static final class Session {
        final int id; final Set<UUID> waiting = new HashSet<>(), watching = new HashSet<>(); int age; boolean started;
        Session(int id) { this.id = id; }
    }

    private static final Map<Integer, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Integer> WATCHER = new HashMap<>();
    private static int nextId = 1;

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cutscene").requires(s -> s.hasPermission(2))
                .then(Commands.literal("play").then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("source", StringArgumentType.greedyString()).executes(c -> play(c, true)))))
                .then(Commands.literal("force").then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("source", StringArgumentType.greedyString()).executes(c -> play(c, false)))))
                .then(Commands.literal("stop").then(Commands.argument("targets", EntityArgument.players()).executes(c -> {
                    int n = 0;
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                        if (WATCHER.containsKey(p.getUUID())) { stopFor(p); n++; }
                    }
                    int fn = n;
                    c.getSource().sendSuccess(() -> Component.literal("§bหยุดคัตซีนของ " + fn + " คน"), true);
                    return n;
                }))));
    }

    private static int play(CommandContext<CommandSourceStack> c, boolean skippable) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String src = StringArgumentType.getString(c, "source").trim();
        if (src.isEmpty() || src.length() > 1000) { c.getSource().sendFailure(Component.literal("ใส่ชื่อไฟล์หรือ URL ของวิดีโอ")); return 0; }
        if (!src.contains("://") && !src.matches("[A-Za-z0-9_\\-./]+")) {
            c.getSource().sendFailure(Component.literal("ชื่อไฟล์ใช้ได้แค่ A-Z 0-9 _ - . /")); return 0;
        }
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(c, "targets");
        Session s = new Session(nextId++);
        for (ServerPlayer p : targets) {
            Integer old = WATCHER.get(p.getUUID());
            if (old != null) stopFor(p);
            s.waiting.add(p.getUUID());
            s.watching.add(p.getUUID());
            WATCHER.put(p.getUUID(), s.id);
            ModMessages.sendToPlayer(new CutsceneS2CPacket(LOAD, s.id, src, skippable), p);
        }
        SESSIONS.put(s.id, s);
        int n = targets.size();
        c.getSource().sendSuccess(() -> Component.literal("§bกำลังโหลดคัตซีนให้ " + n + " คน… เริ่มพร้อมกันเมื่อทุกคนพร้อม"), true);
        return n;
    }

    /** ข้อความจาก client */
    public static void onClient(ServerPlayer p, int action, int id) {
        Session s = SESSIONS.get(id);
        if (s == null || !s.watching.contains(p.getUUID())) return;
        switch (action) {
            case READY -> { s.waiting.remove(p.getUUID()); tryStart(p.server, s); }
            case FAIL -> {
                s.waiting.remove(p.getUUID()); leave(p.getUUID());
                p.displayClientMessage(Component.literal("§cโหลดคัตซีนไม่สำเร็จ (ต้องมี WaterMedia และไฟล์วิดีโอในเครื่อง)"), false);
                tryStart(p.server, s);
            }
            case DONE -> leave(p.getUUID());
        }
    }

    private static void tryStart(MinecraftServer server, Session s) {
        if (s.started || !s.waiting.isEmpty()) return;
        s.started = true;
        for (UUID u : s.watching) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p != null) ModMessages.sendToPlayer(new CutsceneS2CPacket(PLAY, s.id, "", false), p);
        }
    }

    private static void stopFor(ServerPlayer p) {
        Integer id = WATCHER.get(p.getUUID());
        if (id != null) ModMessages.sendToPlayer(new CutsceneS2CPacket(STOP, id, "", false), p);
        leave(p.getUUID());
    }

    private static void leave(UUID u) {
        Integer id = WATCHER.remove(u);
        if (id == null) return;
        Session s = SESSIONS.get(id);
        if (s != null) {
            s.watching.remove(u); s.waiting.remove(u);
            if (s.watching.isEmpty()) SESSIONS.remove(id);
        }
    }

    public static boolean watching(UUID u) { return WATCHER.containsKey(u); }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || SESSIONS.isEmpty()) return;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            s.age++;
            if (!s.started && s.age >= READY_TIMEOUT_TICKS) { s.waiting.clear(); tryStart(e.getServer(), s); }
            if (s.age >= WATCH_TIMEOUT_TICKS) for (UUID u : new ArrayList<>(s.watching)) leave(u);
        }
    }

    /** คนที่กำลังดูคัตซีน: ไม่โดนตี (ระหว่างดูขยับไม่ได้) */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && WATCHER.containsKey(p.getUUID())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { leave(e.getEntity().getUUID()); }

    private CutsceneServer() {}
}
