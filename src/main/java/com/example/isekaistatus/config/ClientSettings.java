package com.example.isekaistatus.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** ไฟล์ตั้งค่าฝั่งผู้เล่น: config/isekaistatus-client.toml */
public final class ClientSettings {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue DATAPAD_RINGTONE;
    public static final ForgeConfigSpec.BooleanValue DATAPAD_NOTIFY_SOUND;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("datapad");
        DATAPAD_RINGTONE = b.comment("เสียงริงโทนตอนสายเข้า").define("ringtone", true);
        DATAPAD_NOTIFY_SOUND = b.comment("เสียงแจ้งเตือนข้อความ/IG").define("notify_sound", true);
        b.pop();
        SPEC = b.build();
    }

    private ClientSettings() {}
}
