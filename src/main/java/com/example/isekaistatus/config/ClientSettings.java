package com.example.isekaistatus.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** ไฟล์ตั้งค่าฝั่งผู้เล่น: config/isekaistatus-client.toml */
public final class ClientSettings {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue TTS_ENABLED;
    public static final ForgeConfigSpec.EnumValue<TtsEngine> TTS_ENGINE;
    public static final ForgeConfigSpec.ConfigValue<String> TTS_VOICE;
    public static final ForgeConfigSpec.DoubleValue TTS_RATE;
    public static final ForgeConfigSpec.IntValue STATUS_AUTO_CLOSE_SECONDS;
    public static final ForgeConfigSpec.BooleanValue DATAPAD_RINGTONE;
    public static final ForgeConfigSpec.BooleanValue DATAPAD_NOTIFY_SOUND;

    public enum TtsEngine {
        /** เสียงแบบใหม่ของ Windows 10/11 (Settings > Time & language > Speech) — รองรับเสียงไทย เช่น Pattara */
        ONECORE,
        /** เสียง SAPI5 แบบเก่า (System.Speech) */
        SAPI
    }

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("อ่านข้อความตอบกลับของ Grok ออกเสียงด้วยเสียงที่ติดตั้งใน Windows").push("tts");
        TTS_ENABLED = b.define("enabled", true);
        TTS_ENGINE = b.comment("ONECORE (แนะนำ, เสียงไทยจาก Language pack) หรือ SAPI").defineEnum("engine", TtsEngine.ONECORE);
        TTS_VOICE = b.comment("ชื่อเสียง (บางส่วนก็ได้) เช่น Pattara หรือรหัสภาษา th-TH, เว้นว่าง = ค่าเริ่มต้นของ Windows",
                "พิมพ์ /grokvoice list ในเกมเพื่อดูรายชื่อเสียงที่มี").define("voice", "th-TH");
        TTS_RATE = b.comment("ความเร็วการพูด (ONECORE: 0.5 - 3.0)").defineInRange("rate", 1.0, 0.5, 3.0);
        b.pop();

        b.push("status_window");
        STATUS_AUTO_CLOSE_SECONDS = b.comment("ถ้าเปิดหน้าต่างสถานะด้วยเสียง ให้ปิดเองหลังกี่วินาที (0 = ไม่ปิดเอง)")
                .defineInRange("voice_auto_close_seconds", 10, 0, 300);
        b.pop();

        b.push("datapad");
        DATAPAD_RINGTONE = b.comment("เสียงริงโทนตอนสายเข้า").define("ringtone", true);
        DATAPAD_NOTIFY_SOUND = b.comment("เสียงแจ้งเตือนข้อความ/IG").define("notify_sound", true);
        b.pop();
        SPEC = b.build();
    }

    private ClientSettings() {}
}
