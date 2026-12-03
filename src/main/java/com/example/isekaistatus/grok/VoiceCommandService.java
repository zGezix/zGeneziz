package com.example.isekaistatus.grok;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.config.GrokConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.net.http.HttpTimeoutException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;

/**
 * ท่อหลัก: (เสียง → STT →) ข้อความ → Grok → ตรวจ whitelist → รันคำสั่ง → ตอบกลับ
 * งานเครือข่ายทั้งหมดเป็น async แล้วค่อยกลับมารันคำสั่งบนเธรดเซิร์ฟเวอร์
 */
public final class VoiceCommandService {
    private static final SttClient STT = new OpenAiSttClient();
    private static final Map<UUID, Deque<Long>> RATE = new ConcurrentHashMap<>();

    public static boolean canUse(ServerPlayer player) {
        return player.hasPermissions(GrokConfig.USE_PERMISSION_LEVEL.get());
    }

    /** ตรวจสิทธิ์ + API key + rate limit; ถ้าไม่ผ่านจะแจ้งผู้เล่นและคืน false */
    private static boolean preCheck(ServerPlayer player) {
        if (!canUse(player)) {
            ReplyManager.sendKey(player, "no_permission");
            return false;
        }
        if (GrokConfig.API_KEY.get().isBlank()) {
            ReplyManager.sendKey(player, "no_api_key");
            return false;
        }
        long now = System.currentTimeMillis();
        Deque<Long> q = RATE.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            if (q.size() >= GrokConfig.COMMANDS_PER_MINUTE.get()) {
                ReplyManager.sendKey(player, "rate_limited");
                return false;
            }
            q.addLast(now);
        }
        return true;
    }

    /** เฟส 0: ข้อความที่พิมพ์ (/grok ...) */
    public static void handleText(ServerPlayer player, String text) {
        if (!preCheck(player)) return;
        askGrok(player.server, player.getUUID(), text);
    }

    /** เฟส 1: เสียงจาก Plasmo Voice (เรียกจากเธรดไหนก็ได้) */
    public static void handleVoice(MinecraftServer server, UUID playerId, byte[] wav, double seconds) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null) return;
            if (seconds < GrokConfig.MIN_SECONDS.get()) {
                ReplyManager.sendKey(player, "too_short");
                return;
            }
            if (!preCheck(player)) return;
            ReplyManager.status(player, "processing");

            STT.transcribe(wav, GrokConfig.STT_LANGUAGE.get()).whenComplete((text, err) -> server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(playerId);
                if (p == null) return;
                if (err != null) {
                    reportError(p, err, "STT");
                    return;
                }
                if (isNoise(text)) {
                    ReplyManager.sendKey(p, "not_heard");
                    return;
                }
                if (GrokConfig.SHOW_HEARD_TEXT.get()) {
                    p.sendSystemMessage(Component.literal("§7(ได้ยิน: " + CommandRegistry.sanitize(text) + ")"));
                }
                askGrok(server, playerId, text);
            }));
        });
    }

    private static void askGrok(MinecraftServer server, UUID playerId, String text) {
        GrokClient.interpret(CommandRegistry.systemPrompt(), text).whenComplete((res, err) -> server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(playerId);
            if (p == null) return;
            if (err != null) {
                reportError(p, err, "Grok");
                return;
            }
            CommandRegistry.execute(p, res);
        }));
    }

    private static boolean isNoise(String text) {
        if (text == null) return true;
        String t = text.replaceAll("[\\p{Punct}\\s]", "");
        if (t.isEmpty()) return true;
        for (String ignore : GrokConfig.STT_IGNORE.get()) {
            if (t.equalsIgnoreCase(ignore.replaceAll("[\\p{Punct}\\s]", ""))) return true;
        }
        return false;
    }

    private static void reportError(ServerPlayer player, Throwable err, String stage) {
        Throwable cause = err instanceof CompletionException && err.getCause() != null ? err.getCause() : err;
        IsekaiStatusMod.LOGGER.warn("[IsekaiStatus] {} request failed: {}", stage, cause.toString());
        boolean timeout = cause instanceof HttpTimeoutException || cause instanceof TimeoutException;
        if (cause instanceof GrokClient.AiException ai && (ai.status == 401 || ai.status == 403)) {
            ReplyManager.sendKey(player, "no_api_key");
        } else {
            ReplyManager.sendKey(player, timeout ? "timeout" : "error");
        }
    }

    public static void forget(UUID id) {
        RATE.remove(id);
    }

    private VoiceCommandService() {}
}
