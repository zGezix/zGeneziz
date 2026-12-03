package com.example.isekaistatus.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ไฟล์ตั้งค่า: config/isekaistatus-common.toml (สร้างเองอัตโนมัติเมื่อเปิดเกม/เซิร์ฟเวอร์ครั้งแรก)
 * Forge ใช้ไฟล์ .toml แทน config.yml — ใส่ API key ในไฟล์นี้ ห้ามใส่ในซอร์สโค้ด
 */
public final class GrokConfig {
    public static final ForgeConfigSpec SPEC;

    // ---- AI (Grok / Groq / OpenAI-compatible) ----
    public static final ForgeConfigSpec.ConfigValue<String> API_KEY;
    public static final ForgeConfigSpec.ConfigValue<String> BASE_URL;
    public static final ForgeConfigSpec.ConfigValue<String> MODEL;
    public static final ForgeConfigSpec.BooleanValue JSON_MODE;
    public static final ForgeConfigSpec.ConfigValue<String> REASONING_EFFORT;
    public static final ForgeConfigSpec.IntValue MAX_TOKENS;
    public static final ForgeConfigSpec.IntValue TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<String> ASSISTANT_NAME;
    public static final ForgeConfigSpec.ConfigValue<String> PERSONA;

    // ---- Speech-to-text ----
    public static final ForgeConfigSpec.ConfigValue<String> STT_API_KEY;
    public static final ForgeConfigSpec.ConfigValue<String> STT_BASE_URL;
    public static final ForgeConfigSpec.ConfigValue<String> STT_MODEL;
    public static final ForgeConfigSpec.ConfigValue<String> STT_LANGUAGE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> STT_IGNORE;

    // ---- Voice ----
    public static final ForgeConfigSpec.DoubleValue MAX_SECONDS;
    public static final ForgeConfigSpec.DoubleValue MIN_SECONDS;
    public static final ForgeConfigSpec.BooleanValue SHOW_HEARD_TEXT;

    // ---- Display ----
    public static final ForgeConfigSpec.EnumValue<DisplayMode> DISPLAY_MODE;
    public static final ForgeConfigSpec.ConfigValue<String> REPLY_FORMAT;
    public static final ForgeConfigSpec.BooleanValue SEND_TTS;

    // ---- Limits / permission ----
    public static final ForgeConfigSpec.IntValue COMMANDS_PER_MINUTE;
    public static final ForgeConfigSpec.IntValue USE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue WORLD_ACTION_PERMISSION_LEVEL;

    // ---- Respawn crystals ----
    public static final ForgeConfigSpec.BooleanValue RESPAWN_ENABLED;
    public static final ForgeConfigSpec.IntValue SPECTATOR_SECONDS;

    // ---- Arena effect ----
    public static final ForgeConfigSpec.BooleanValue ARENA_EFFECT_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> ARENA_EFFECT;
    public static final ForgeConfigSpec.DoubleValue ARENA_EFFECT_INTERVAL;

    // ---- Counter Burst ----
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

    // ---- Replies ----
    public static final Map<String, ForgeConfigSpec.ConfigValue<String>> REPLIES = new LinkedHashMap<>();

    public enum DisplayMode { CHAT, ACTION_BAR, BOTH }

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("AI ที่ตีความคำสั่ง (รูปแบบ OpenAI-compatible)",
                "Groq (คีย์ขึ้นต้น gsk_): base_url = https://api.groq.com/openai/v1",
                "xAI Grok (คีย์ขึ้นต้น xai-): base_url = https://api.x.ai/v1 , model เช่น grok-3-mini").push("ai");
        API_KEY = b.comment("API key — ห้ามแชร์ให้คนอื่น").define("api_key", "");
        BASE_URL = b.define("base_url", "https://api.groq.com/openai/v1");
        MODEL = b.comment("Groq: openai/gpt-oss-120b (แนะนำ) / openai/gpt-oss-20b (เร็วกว่า)").define("model", "openai/gpt-oss-120b");
        REASONING_EFFORT = b.comment("โมเดลที่คิดก่อนตอบ (gpt-oss): low / medium / high — เว้นว่างถ้า provider/โมเดลไม่รองรับ").define("reasoning_effort", "low");
        MAX_TOKENS = b.defineInRange("max_tokens", 1024, 64, 8192);
        JSON_MODE = b.comment("ส่ง response_format=json_object (ปิดถ้า provider ไม่รองรับ)").define("json_mode", true);
        TIMEOUT_SECONDS = b.defineInRange("timeout_seconds", 15, 3, 120);
        ASSISTANT_NAME = b.comment("ชื่อที่แสดงหน้าข้อความ เช่น Grok: ...").define("assistant_name", "Grok");
        PERSONA = b.comment("บุคลิกตอนคุยเล่น (action = chat)")
                .define("persona", "คุณคือ Grok ผู้ช่วยประจำโลกต่างมิติ พูดสั้น สุภาพ เป็นกันเอง");
        b.pop();

        b.comment("ถอดเสียงเป็นข้อความ (Whisper แบบ OpenAI-compatible)",
                "ใช้ Groq: base_url = https://api.groq.com/openai/v1 , model = whisper-large-v3-turbo",
                "รันในเครื่อง: ตั้ง base_url เป็นเซิร์ฟเวอร์ Whisper ที่รองรับ /audio/transcriptions เช่น http://127.0.0.1:8000/v1").push("stt");
        STT_API_KEY = b.comment("เว้นว่าง = ใช้ ai.api_key").define("api_key", "");
        STT_BASE_URL = b.define("base_url", "https://api.groq.com/openai/v1");
        STT_MODEL = b.define("model", "whisper-large-v3-turbo");
        STT_LANGUAGE = b.comment("th = ไทย, en = อังกฤษ, เว้นว่าง = ตรวจจับเอง").define("language", "th");
        STT_IGNORE = b.comment("ข้อความที่ Whisper มักเดาขึ้นมาเองตอนเงียบ — ถ้าได้ข้อความนี้จะถือว่าไม่ได้ยิน")
                .defineList("ignore_phrases", List.of("ขอบคุณที่รับชม", "ซับไตเติ้ลโดย", "Thank you for watching", "Thanks for watching"), o -> o instanceof String);
        b.pop();

        b.push("voice");
        MAX_SECONDS = b.comment("เวลาพูดสูงสุดต่อครั้ง (วินาที)").defineInRange("max_seconds", 10.0, 1.0, 30.0);
        MIN_SECONDS = b.comment("เสียงที่สั้นกว่านี้จะถูกทิ้ง").defineInRange("min_seconds", 0.3, 0.1, 5.0);
        SHOW_HEARD_TEXT = b.comment("แสดงข้อความที่ถอดได้ให้ผู้พูดเห็น").define("show_heard_text", true);
        b.pop();

        b.push("display");
        DISPLAY_MODE = b.comment("CHAT / ACTION_BAR / BOTH").defineEnum("mode", DisplayMode.CHAT);
        REPLY_FORMAT = b.comment("%1$s = ชื่อ assistant, %2$s = ข้อความ (ใช้โค้ดสี § ได้)").define("format", "§b%1$s: §f%2$s");
        SEND_TTS = b.comment("ส่งข้อความตอบกลับให้ client อ่านออกเสียงด้วยเสียงของ Windows (client ปิดเองได้)").define("send_tts_to_client", true);
        b.pop();

        b.push("limits");
        COMMANDS_PER_MINUTE = b.comment("จำนวนคำสั่งสูงสุดต่อผู้เล่นต่อนาที").defineInRange("commands_per_minute", 6, 1, 120);
        USE_PERMISSION_LEVEL = b.comment("ระดับ OP ขั้นต่ำที่ใช้ระบบ Grok ได้ (2 = เฉพาะ OP, 0 = ทุกคน)").defineInRange("use_permission_level", 2, 0, 4);
        WORLD_ACTION_PERMISSION_LEVEL = b.comment("ระดับ OP ขั้นต่ำสำหรับคำสั่งที่เปลี่ยนทั้งโลก (เวลา/สภาพอากาศ)").defineInRange("world_action_permission_level", 2, 0, 4);
        b.pop();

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

        b.comment("ข้อความตอบกลับของแต่ละ action (แก้ได้ตามใจ)").push("replies");
        reply(b, "show_status", "กำลังแสดงหน้าต่างสถานะ");
        reply(b, "set_time_day", "กำลังปรับเป็นกลางวัน");
        reply(b, "set_time_night", "กำลังปรับเป็นกลางคืน");
        reply(b, "set_weather_clear", "กำลังปรับสภาพอากาศให้แจ่มใส");
        reply(b, "set_weather_rain", "กำลังทำให้ฝนตก");
        reply(b, "set_weather_thunder", "กำลังเรียกพายุฟ้าคะนอง");
        reply(b, "unknown", "ไม่เข้าใจคำสั่ง ลองพูดอีกครั้ง");
        reply(b, "invalid_params", "คำสั่งนี้ใช้ค่าที่ให้มาไม่ได้");
        reply(b, "no_permission", "คุณไม่มีสิทธิ์ใช้คำสั่งนี้");
        reply(b, "rate_limited", "สั่งถี่เกินไป รอสักครู่นะ");
        reply(b, "too_short", "เสียงสั้นเกินไป กดค้างแล้วพูดใหม่อีกครั้ง");
        reply(b, "not_heard", "ไม่ได้ยินเสียงพูด ลองใหม่อีกครั้ง");
        reply(b, "timeout", "ระบบตอบช้าเกินไป ลองใหม่อีกครั้ง");
        reply(b, "error", "ขออภัย ระบบมีปัญหา ลองใหม่ภายหลัง");
        reply(b, "no_api_key", "ยังไม่ได้ตั้งค่า API key (แจ้งแอดมินเซิร์ฟเวอร์)");
        reply(b, "listening", "● กำลังฟัง...");
        reply(b, "processing", "กำลังประมวลผล...");
        reply(b, "max_length", "ครบเวลาพูดสูงสุดแล้ว ปล่อยปุ่มได้เลย");
        b.pop();

        SPEC = b.build();
    }

    private static void reply(ForgeConfigSpec.Builder b, String key, String def) {
        REPLIES.put(key, b.define(key, def));
    }

    public static String reply(String key) {
        ForgeConfigSpec.ConfigValue<String> v = REPLIES.get(key);
        return v == null ? key : v.get();
    }

    public static String sttApiKey() {
        String k = STT_API_KEY.get();
        return (k == null || k.isBlank()) ? API_KEY.get() : k;
    }

    private GrokConfig() {}
}
