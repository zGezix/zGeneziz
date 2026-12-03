package com.example.isekaistatus.voice;

import com.example.isekaistatus.IsekaiStatusMod;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.AddonLoaderScope;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.server.PlasmoVoiceServer;

import java.util.UUID;

/** Plasmo Voice addon (ฝั่งเซิร์ฟเวอร์): เสียงโทรศัพท์ของ Datapad */
@Addon(id = "pv-addon-isekai-phone", scope = AddonLoaderScope.SERVER, version = "3.0.0", authors = {"Celestix Project"})
public final class VoiceAddon implements AddonInitializer {
    @InjectPlasmoVoice
    private PlasmoVoiceServer voiceServer;

    private PhoneVoice phone;

    @Override
    public void onAddonInitialize() {
        try {
            phone = new PhoneVoice(voiceServer, this, new UUID(0L, 0L));
            phone.init();
        } catch (Throwable t) {
            IsekaiStatusMod.LOGGER.error("[IsekaiStatus] Datapad phone voice failed to start", t);
        }
    }

    @Override
    public void onAddonShutdown() {
        if (phone != null) phone.shutdown();
    }
}
