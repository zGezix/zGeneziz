package com.example.isekaistatus.voice;

import su.plo.voice.api.server.PlasmoVoiceServer;

/** แยกคลาสไว้ — ถูกเรียกเฉพาะตอนที่ติดตั้ง Plasmo Voice เท่านั้น */
public final class VoiceAddonLoader {
    public static void load() {
        PlasmoVoiceServer.getAddonsLoader().load(new VoiceAddon());
    }

    private VoiceAddonLoader() {}
}
