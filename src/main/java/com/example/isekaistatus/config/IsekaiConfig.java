package com.example.isekaistatus.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** ไฟล์ตั้งค่าฝั่งเซิร์ฟเวอร์: config/isekaistatus-common.toml */
public final class IsekaiConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue RESPAWN_ENABLED;
    public static final ForgeConfigSpec.IntValue SPECTATOR_SECONDS;

    public static final ForgeConfigSpec.BooleanValue ARENA_EFFECT_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> ARENA_EFFECT;
    public static final ForgeConfigSpec.DoubleValue ARENA_EFFECT_INTERVAL;

    public static final ForgeConfigSpec.BooleanValue BURST_ENABLED;
    public static final ForgeConfigSpec.IntValue BURST_HITS;
    public static final ForgeConfigSpec.DoubleValue BURST_WINDOW;
    public static final ForgeConfigSpec.IntValue BURST_MAX_CHARGES;
    public static final ForgeConfigSpec.DoubleValue BURST_RADIUS;
    public static final ForgeConfigSpec.DoubleValue BURST_KNOCKBACK;
    public static final ForgeConfigSpec.BooleanValue BURST_KNOCKDOWN;
    public static final ForgeConfigSpec.BooleanValue BURST_ONLY_ARENA;
    public static final ForgeConfigSpec.BooleanValue BURST_REQUIRE_PASSIVE;
    public static final ForgeConfigSpec.DoubleValue BURST_IFRAME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("respawn");
        RESPAWN_ENABLED = b.comment("เปิดระบบตายแล้วเกิดที่คริสตัลของทีม").define("enabled", true);
        SPECTATOR_SECONDS = b.comment("เวลาที่เป็น spectator ก่อนเกิดใหม่").defineInRange("spectator_seconds", 5, 0, 120);
        b.pop();

        b.comment("เอฟเฟกต์ Effekseer กลางสนามประลอง (ต้องมี mod AAA Particles + AAA Particles Command)").push("arena");
        ARENA_EFFECT_ENABLED = b.define("effect_enabled", true);
        ARENA_EFFECT = b.comment("ไฟล์ assets/<namespace>/effeks/<ชื่อ>.efkefc").define("effect", "isekaistatus:arena_center");
        ARENA_EFFECT_INTERVAL = b.comment("เล่นซ้ำทุกกี่วินาทีระหว่างมีคนในสนาม").defineInRange("effect_interval_seconds", 4.5, 1.0, 60.0);
        b.pop();

        b.comment("Counter Burst: โดนคอมโบถี่ๆ จะได้ชาร์จ 1 ครั้ง (เก็บไว้ใช้ทีหลังได้) กดปุ่มเพื่อระเบิดคลื่นพลังผลักศัตรูรอบตัว").push("combo_burst");
        BURST_ENABLED = b.define("enabled", true);
        BURST_HITS = b.comment("ต้องโดนตีกี่ครั้งติดกัน").defineInRange("hits_needed", 5, 2, 50);
        BURST_WINDOW = b.comment("แต่ละครั้งห่างกันไม่เกินกี่วินาที (เกินนี้นับใหม่)").defineInRange("combo_window_seconds", 2.5, 0.5, 10.0);
        BURST_MAX_CHARGES = b.comment("เก็บชาร์จได้สูงสุดกี่ครั้ง").defineInRange("max_charges", 1, 1, 9);
        BURST_RADIUS = b.defineInRange("radius", 5.0, 1.0, 20.0);
        BURST_KNOCKBACK = b.comment("แรงผลัก").defineInRange("knockback", 1.8, 0.1, 6.0);
        BURST_KNOCKDOWN = b.comment("ใช้ท่าล้มนอนของ Epic Fight กับคนที่โดนผลัก (ถ้ามี Epic Fight)").define("epicfight_knockdown", true);
        BURST_ONLY_ARENA = b.comment("ได้ชาร์จเฉพาะตอนอยู่ในสนามประลอง").define("only_in_arena", false);
        BURST_REQUIRE_PASSIVE = b.comment("ต้องใส่สกิล passive 'Counter Burst' ของ Epic Fight ก่อนถึงจะใช้ได้").define("require_epicfight_passive", true);
        BURST_IFRAME = b.comment("คนที่กดระเบิดจะอมตะ (i-frame) กี่วินาที").defineInRange("iframe_seconds", 0.5, 0.0, 5.0);
        b.pop();

        SPEC = b.build();
    }

    private IsekaiConfig() {}
}
