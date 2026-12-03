package com.example.isekaistatus.voice;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.datapad.CallManager;
import su.plo.slib.api.permission.PermissionDefault;
import su.plo.voice.api.event.EventPriority;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.audio.capture.ServerActivation;
import su.plo.voice.api.server.audio.line.ServerSourceLine;
import su.plo.voice.api.server.audio.source.ServerDirectSource;
import su.plo.voice.api.server.event.audio.source.PlayerSpeakEndEvent;
import su.plo.voice.api.server.event.audio.source.PlayerSpeakEvent;
import su.plo.voice.api.server.player.VoicePlayer;
import su.plo.voice.api.server.player.VoiceServerPlayer;
import su.plo.voice.proto.data.audio.codec.opus.OpusDecoderInfo;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * เสียงโทรศัพท์ Datapad ผ่าน Plasmo Voice
 * - ไลน์เสียง "โทรศัพท์" → ผู้เล่นปรับดัง/เบาได้ในเมนู Plasmo (V → ระดับเสียง)
 * - ระหว่างคุยสาย เสียงพูดปกติจะถูกส่งต่อให้คู่สายด้วย (คนข้างๆ ยังได้ยินตามปกติ)
 * - ปุ่ม "โทรศัพท์ (กระซิบ)" = พูดให้คู่สายได้ยินคนเดียว คนข้างๆ ไม่ได้ยิน
 */
final class PhoneVoice {
    static final String LINE = "isekai_phone", ACTIVATION = "isekai_phone";
    private final PlasmoVoiceServer voice;
    private final Object addon;
    private final UUID ignoredActivation;
    private ServerSourceLine line;
    private ServerActivation activation;
    /** key = ผู้ฟัง:ผู้พูด */
    private final Map<String, ServerDirectSource> sources = new ConcurrentHashMap<>();

    PhoneVoice(PlasmoVoiceServer voice, Object addon, UUID ignoredActivation) {
        this.voice = voice;
        this.addon = addon;
        this.ignoredActivation = ignoredActivation;
    }

    void init() {
        line = voice.getSourceLineManager()
                .createBuilder(addon, LINE, "pv.activation.isekai_phone", "plasmovoice:textures/icons/speaker_radio.png", 60)
                .setDefaultVolume(1.0)
                .build();

        voice.getActivationManager().unregister(ACTIVATION);
        activation = voice.getActivationManager().createBuilder(
                        addon, ACTIVATION, "pv.activation.isekai_phone_private",
                        "plasmovoice:textures/icons/microphone_radio.png", "pv.activation.isekai_phone", 60)
                .setProximity(false)
                .setTransitive(false)
                .setStereoSupported(false)
                .setPermissionDefault(PermissionDefault.TRUE)
                .build();
        activation.onPlayerActivation((player, packet) -> {
            forward(player, packet.getSequenceNumber(), packet.getData());
            return ServerActivation.Result.HANDLED;
        });
        activation.onPlayerActivationEnd((player, packet) -> {
            end(player, packet.getSequenceNumber());
            return ServerActivation.Result.HANDLED;
        });

        voice.getEventBus().register(addon, PlayerSpeakEvent.class, EventPriority.LOW, e -> {
            UUID act = e.getPacket().getActivationId();
            if (act.equals(ignoredActivation) || act.equals(activation.getId()) || e.getPacket().isStereo()) return;
            forward(e.getPlayer(), e.getPacket().getSequenceNumber(), e.getPacket().getData());
        });
        voice.getEventBus().register(addon, PlayerSpeakEndEvent.class, EventPriority.LOW, e -> {
            UUID act = e.getPacket().getActivationId();
            if (act.equals(ignoredActivation) || act.equals(activation.getId())) return;
            end(e.getPlayer(), e.getPacket().getSequenceNumber());
        });

        CallManager.onCallEnded = this::removeFor;
        IsekaiStatusMod.LOGGER.info("[IsekaiStatus] Datapad phone voice ready");
    }

    void shutdown() {
        CallManager.onCallEnded = u -> {};
        sources.values().forEach(s -> { try { line.removeSource(s); } catch (Throwable ignored) {} });
        sources.clear();
        voice.getActivationManager().unregister(ACTIVATION);
    }

    private ServerDirectSource source(UUID listener, VoicePlayer speaker) {
        UUID sp = speaker.getInstance().getUuid();
        String key = listener + ":" + sp;
        ServerDirectSource s = sources.get(key);
        if (s != null) return s;
        Optional<VoiceServerPlayer> lp = voice.getPlayerManager().getPlayerById(listener);
        if (lp.isEmpty()) return null;
        s = line.createDirectSource(lp.get(), false, new OpusDecoderInfo(), src -> {});
        s.setSender(speaker);
        sources.put(key, s);
        return s;
    }

    private void forward(VoicePlayer speaker, long seq, byte[] data) {
        UUID me = speaker.getInstance().getUuid();
        UUID partner = CallManager.activePartner(me);
        if (partner == null || CallManager.isMuted(me)) return;
        ServerDirectSource s = source(partner, speaker);
        if (s != null) s.sendAudioFrame(data, seq);
    }

    private void end(VoicePlayer speaker, long seq) {
        UUID partner = CallManager.activePartner(speaker.getInstance().getUuid());
        if (partner == null) return;
        ServerDirectSource s = sources.get(partner + ":" + speaker.getInstance().getUuid());
        if (s != null) s.sendAudioEnd(seq);
    }

    private void removeFor(UUID id) {
        String ids = id.toString();
        sources.entrySet().removeIf(en -> {
            if (!en.getKey().contains(ids)) return false;
            try { line.removeSource(en.getValue()); } catch (Throwable ignored) {}
            return true;
        });
    }
}
