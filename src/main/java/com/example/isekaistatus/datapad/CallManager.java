package com.example.isekaistatus.datapad;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** การโทร 1-1 ระหว่าง Datapad: กดโทร → สายเข้า (30 วิ) → รับ → คุยผ่าน Plasmo Voice */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
public final class CallManager {
    public static final int IDLE = 0, OUTGOING = 1, INCOMING = 2, ACTIVE = 3;
    private static final long RING_MS = 30_000;

    private static final class Call {
        final UUID caller, callee;
        volatile boolean active;
        final long created = System.currentTimeMillis();
        volatile long started;
        Call(UUID a, UUID b) { caller = a; callee = b; }
        UUID other(UUID me) { return me.equals(caller) ? callee : caller; }
    }

    private static final Map<UUID, Call> CALLS = new ConcurrentHashMap<>();
    /** Plasmo Voice ตั้งค่าไว้ เพื่อลบแหล่งเสียงตอนวางสาย */
    public static volatile Consumer<UUID> onCallEnded = u -> {};

    /** คู่สายที่กำลังคุยอยู่ (ใช้จากเธรดเสียงของ Plasmo) */
    public static UUID activePartner(UUID id) {
        Call c = CALLS.get(id);
        return c != null && c.active ? c.other(id) : null;
    }

    public static boolean busy(UUID id) { return CALLS.containsKey(id); }

    private static final java.util.Set<UUID> MUTED = ConcurrentHashMap.newKeySet();

    public static boolean isMuted(UUID id) { return MUTED.contains(id); }

    public static void toggleMute(ServerPlayer p) {
        Call c = CALLS.get(p.getUUID());
        if (c == null) return;
        if (!MUTED.remove(p.getUUID())) MUTED.add(p.getUUID());
        sendState(p.server, c);
    }

    public static void start(ServerPlayer caller, UUID calleeId) {
        MinecraftServer server = caller.server;
        DatapadData d = DatapadData.get(server);
        ServerPlayer callee = server.getPlayerList().getPlayer(calleeId);
        if (calleeId.equals(caller.getUUID())) { DatapadServer.toast(caller, "โทรหาตัวเองไม่ได้"); return; }
        if (busy(caller.getUUID())) { DatapadServer.toast(caller, "คุณกำลังอยู่ในสาย"); return; }
        if (callee == null || !DatapadServer.hasDatapad(callee)) {
            DatapadServer.toast(caller, "เลขหมายที่ท่านเรียก ไม่สามารถติดต่อได้ในขณะนี้");
            d.addCall(caller.getUUID(), calleeId, true, true);
            d.addCall(calleeId, caller.getUUID(), false, true);
            return;
        }
        if (busy(calleeId)) { DatapadServer.toast(caller, "สายไม่ว่าง"); return; }
        Call c = new Call(caller.getUUID(), calleeId);
        CALLS.put(c.caller, c);
        CALLS.put(c.callee, c);
        sendState(server, c);
    }

    public static void accept(ServerPlayer p) {
        Call c = CALLS.get(p.getUUID());
        if (c == null || c.active || !c.callee.equals(p.getUUID())) return;
        c.started = System.currentTimeMillis();
        c.active = true;
        sendState(p.server, c);
    }

    /** วาง/ปฏิเสธสาย (ใครก็ได้ในสาย) */
    public static void hangUp(MinecraftServer server, UUID id) {
        Call c = CALLS.get(id);
        if (c == null) return;
        end(server, c);
    }

    private static void end(MinecraftServer server, Call c) {
        CALLS.remove(c.caller, c);
        CALLS.remove(c.callee, c);
        MUTED.remove(c.caller);
        MUTED.remove(c.callee);
        DatapadData d = DatapadData.get(server);
        boolean missed = !c.active;
        d.addCall(c.caller, c.callee, true, missed);
        d.addCall(c.callee, c.caller, false, missed);
        try { onCallEnded.accept(c.caller); onCallEnded.accept(c.callee); } catch (Throwable ignored) {}
        for (UUID u : new UUID[]{c.caller, c.callee}) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p != null) {
                ModMessages.sendToPlayer(new CallStateS2CPacket(IDLE, "", "", 0, false), p);
                DatapadServer.refresh(p);
            }
        }
        if (missed) {
            ServerPlayer callee = server.getPlayerList().getPlayer(c.callee);
            if (callee != null) DatapadServer.notify(callee, 1, "สายที่ไม่ได้รับ", d.display(c.callee, c.caller));
        }
    }

    private static void sendState(MinecraftServer server, Call c) {
        DatapadData d = DatapadData.get(server);
        long elapsed = c.active ? System.currentTimeMillis() - c.started : 0;
        ServerPlayer a = server.getPlayerList().getPlayer(c.caller), b = server.getPlayerList().getPlayer(c.callee);
        if (a != null) ModMessages.sendToPlayer(new CallStateS2CPacket(c.active ? ACTIVE : OUTGOING,
                d.display(c.caller, c.callee), d.numbers.getOrDefault(c.callee, ""), elapsed, MUTED.contains(c.caller)), a);
        if (b != null) ModMessages.sendToPlayer(new CallStateS2CPacket(c.active ? ACTIVE : INCOMING,
                d.display(c.callee, c.caller), d.numbers.getOrDefault(c.caller, ""), elapsed, MUTED.contains(c.callee)), b);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || CALLS.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        if (server.getTickCount() % 10 != 0) return;
        long now = System.currentTimeMillis();
        for (Call c : CALLS.values().stream().distinct().toList()) {
            boolean gone = server.getPlayerList().getPlayer(c.caller) == null || server.getPlayerList().getPlayer(c.callee) == null;
            if (gone || (!c.active && now - c.created > RING_MS)) end(server, c);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) hangUp(p.server, p.getUUID());
    }

    private CallManager() {}
}
