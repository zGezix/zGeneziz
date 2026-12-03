package com.example.isekaistatus.voice;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.config.GrokConfig;
import com.example.isekaistatus.grok.ReplyManager;
import com.example.isekaistatus.grok.VoiceCommandService;
import com.example.isekaistatus.grok.WavUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;
import su.plo.slib.api.permission.PermissionDefault;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.AddonLoaderScope;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.audio.codec.AudioDecoder;
import su.plo.voice.api.encryption.Encryption;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.audio.capture.ServerActivation;
import su.plo.voice.api.server.player.VoicePlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plasmo Voice addon (ฝั่งเซิร์ฟเวอร์)
 * - ลงทะเบียน activation "Grok" ใหม่ → ผู้เล่นตั้งปุ่ม push-to-talk ได้เองในหน้าตั้งค่าเสียง (ปุ่ม V)
 * - ทุกแพ็กเก็ตของ activation นี้ตอบ HANDLED → Plasmo Voice จะไม่ส่งต่อให้ผู้เล่นคนอื่นได้ยิน
 * - รวบเสียงตลอดที่กดปุ่ม ปล่อยปุ่มแล้วค่อยถอดรหัส Opus → PCM → WAV แล้วส่งเข้า STT ครั้งเดียว
 *
 * อ้างอิง API ของ Plasmo Voice 2.1.x (ตรวจกับซอร์สโค้ด tag 2.1.17):
 *   ServerActivationManager#createBuilder, ServerActivation#onPlayerActivation/Start/End,
 *   PlasmoVoiceServer#createOpusDecoder, #getDefaultEncryption, #getConfig().voice().sampleRate()
 */
@Addon(id = "pv-addon-isekai-grok", scope = AddonLoaderScope.SERVER, version = "2.0.0", authors = {"Thanapat"})
public final class VoiceAddon implements AddonInitializer {
    public static final String ACTIVATION_NAME = "isekai_grok";

    @InjectPlasmoVoice
    private PlasmoVoiceServer voiceServer;

    private ServerActivation activation;
    private PhoneVoice phone;
    private final Map<UUID, Recording> recordings = new ConcurrentHashMap<>();
    private final ExecutorService decodeExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "IsekaiStatus-VoiceDecode");
        t.setDaemon(true);
        return t;
    });

    private static final class Recording {
        final List<long[]> order = new ArrayList<>();      // [sequence, index]
        final List<byte[]> frames = new ArrayList<>();
        boolean overLimit = false;
    }

    @Override
    public void onAddonInitialize() {
        voiceServer.getActivationManager().unregister(ACTIVATION_NAME);
        activation = voiceServer.getActivationManager().createBuilder(
                        this,
                        ACTIVATION_NAME,
                        "pv.activation.isekai_grok",                    // ชื่อที่แสดง (แปลใน lang ของ mod)
                        "plasmovoice:textures/icons/microphone.png",
                        "pv.activation.isekai_grok",                    // permission
                        100)
                .setProximity(false)
                .setTransitive(false)
                .setStereoSupported(false)
                .setPermissionDefault(PermissionDefault.OP)            // ให้เฉพาะ OP เห็นปุ่มนี้
                .build();

        activation.onPlayerActivationStart(this::onStart);
        activation.onPlayerActivation((player, packet) -> {
            onFrame(player, packet.getSequenceNumber(), packet.getData());
            return ServerActivation.Result.HANDLED; // ไม่ส่งเสียงต่อให้ใคร
        });
        activation.onPlayerActivationEnd((player, packet) -> {
            onEnd(player);
            return ServerActivation.Result.HANDLED;
        });
        IsekaiStatusMod.LOGGER.info("[IsekaiStatus] Registered Plasmo Voice activation '{}'", ACTIVATION_NAME);
        try {
            phone = new PhoneVoice(voiceServer, this, activation.getId());
            phone.init();
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.error("[IsekaiStatus] Datapad phone voice failed to start", t);
        }
    }

    @Override
    public void onAddonShutdown() {
        if (phone != null) phone.shutdown();
        if (activation != null) voiceServer.getActivationManager().unregister(ACTIVATION_NAME);
        recordings.clear();
        decodeExecutor.shutdownNow();
    }

    private static UUID uuid(VoicePlayer player) {
        return player.getInstance().getUuid();
    }

    private void onStart(VoicePlayer player) {
        UUID id = uuid(player);
        recordings.put(id, new Recording());
        withPlayer(id, p -> ReplyManager.status(p, "listening"));
    }

    private void onFrame(VoicePlayer player, long sequence, byte[] encrypted) {
        UUID id = uuid(player);
        Recording rec = recordings.computeIfAbsent(id, k -> new Recording());
        int maxFrames = (int) (GrokConfig.MAX_SECONDS.get() * 50); // 1 เฟรม = 20ms
        boolean notify = false;
        synchronized (rec) {
            if (rec.frames.size() >= maxFrames) {
                if (!rec.overLimit) { rec.overLimit = true; notify = true; }
            } else {
                rec.order.add(new long[]{sequence, rec.frames.size()});
                rec.frames.add(encrypted);
            }
        }
        if (notify) withPlayer(id, p -> ReplyManager.status(p, "max_length"));
    }

    private void onEnd(VoicePlayer player) {
        UUID id = uuid(player);
        Recording rec = recordings.remove(id);
        if (rec == null) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        decodeExecutor.submit(() -> {
            List<byte[]> ordered;
            synchronized (rec) {
                List<long[]> order = new ArrayList<>(rec.order);
                order.sort(Comparator.comparingLong(a -> a[0])); // UDP อาจมาไม่เรียงลำดับ
                ordered = new ArrayList<>(order.size());
                for (long[] o : order) ordered.add(rec.frames.get((int) o[1]));
            }
            int sampleRate = voiceServer.getConfig() != null ? voiceServer.getConfig().voice().sampleRate() : 48000;
            short[] pcm = decode(ordered);
            double seconds = pcm.length / (double) sampleRate;
            VoiceCommandService.handleVoice(server, id, WavUtil.toWav(pcm, sampleRate), seconds);
        });
    }

    private short[] decode(List<byte[]> frames) {
        Encryption encryption = voiceServer.getDefaultEncryption();
        AudioDecoder decoder = voiceServer.createOpusDecoder(false);
        List<short[]> out = new ArrayList<>(frames.size());
        int total = 0;
        try {
            for (byte[] f : frames) {
                try {
                    short[] s = decoder.decode(encryption.decrypt(f));
                    out.add(s);
                    total += s.length;
                } catch (Exception ignored) {
                    // เฟรมเสีย ข้ามไป
                }
            }
        } finally {
            decoder.close();
        }
        short[] pcm = new short[total];
        int pos = 0;
        for (short[] s : out) {
            System.arraycopy(s, 0, pcm, pos, s.length);
            pos += s.length;
        }
        return pcm;
    }

    private static void withPlayer(UUID id, java.util.function.Consumer<ServerPlayer> action) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && VoiceCommandService.canUse(p)) action.accept(p);
        });
    }
}
