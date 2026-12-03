package com.example.isekaistatus.grok;

import com.example.isekaistatus.config.GrokConfig;
import com.example.isekaistatus.network.ModMessages;
import com.example.isekaistatus.network.OpenStatusS2CPacket;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Whitelist ของคำสั่งที่ AI สั่งได้ — รันเฉพาะ action ที่ลงทะเบียนที่นี่เท่านั้น ไม่มีการรันคำสั่งดิบจาก AI
 *
 * เพิ่มคำสั่งใหม่: register(new Action("ชื่อ", "คำอธิบาย", "params", ตัวอย่าง, เปลี่ยนทั้งโลกไหม, handler))
 * แล้วเพิ่มข้อความตอบกลับใน config ส่วน [replies]
 */
public final class CommandRegistry {

    @FunctionalInterface
    public interface Handler {
        /** @return key ของข้อความตอบกลับใน config, หรือ null ถ้าพารามิเตอร์ไม่ถูกต้อง */
        String run(ServerPlayer player, JsonObject params);
    }

    public record Action(String name, String description, String paramsHint, List<String> examples,
                         boolean worldAction, Handler handler) {}

    private static final Map<String, Action> ACTIONS = new LinkedHashMap<>();

    static {
        register(new Action("show_status", "เปิดหน้าต่างสถานะ (status window) ของผู้เล่น", "{}",
                List.of("สเตตัส", "เปิดสถานะ", "status", "ดูค่าพลัง"), false,
                (p, params) -> {
                    ModMessages.sendToPlayer(new OpenStatusS2CPacket(true), p);
                    return "show_status";
                }));

        register(new Action("set_time", "เปลี่ยนเวลาในเกม", "{\"value\": \"day\" | \"night\" | \"noon\" | \"midnight\"}",
                List.of("ทำให้เป็นกลางวัน", "ขอกลางคืน", "make it night"), true,
                (p, params) -> {
                    String v = str(params, "value");
                    long time;
                    String key;
                    switch (v) {
                        case "day", "morning" -> { time = 1000; key = "set_time_day"; }
                        case "noon" -> { time = 6000; key = "set_time_day"; }
                        case "night" -> { time = 13000; key = "set_time_night"; }
                        case "midnight" -> { time = 18000; key = "set_time_night"; }
                        default -> { return null; }
                    }
                    for (ServerLevel level : p.server.getAllLevels()) level.setDayTime(time);
                    return key;
                }));

        register(new Action("set_weather", "เปลี่ยนสภาพอากาศ", "{\"value\": \"clear\" | \"rain\" | \"thunder\"}",
                List.of("หยุดฝนที", "ขอฝนตก", "ฟ้าผ่า", "clear weather"), true,
                (p, params) -> {
                    ServerLevel level = p.server.overworld();
                    switch (str(params, "value")) {
                        case "clear", "sun", "sunny" -> { level.setWeatherParameters(6000, 0, false, false); return "set_weather_clear"; }
                        case "rain" -> { level.setWeatherParameters(0, 6000, true, false); return "set_weather_rain"; }
                        case "thunder", "storm" -> { level.setWeatherParameters(0, 6000, true, true); return "set_weather_thunder"; }
                        default -> { return null; }
                    }
                }));

        // chat / unknown ถูกจัดการพิเศษใน execute() แต่ลงทะเบียนไว้ให้ไปอยู่ใน prompt
        register(new Action("chat", "ผู้เล่นคุยเล่นหรือถามเรื่องที่ไม่ใช่คำสั่ง — ตอบสั้นๆ ในฟิลด์ reply", "{}",
                List.of("สวัสดี", "เธอชื่ออะไร"), false, (p, params) -> null));
        register(new Action("unknown", "ฟังไม่ออก/ไม่เข้าใจว่าต้องการอะไร", "{}", List.of(), false, (p, params) -> "unknown"));
    }

    public static void register(Action action) {
        ACTIONS.put(action.name(), action);
    }

    public static String systemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("You are the voice-command interpreter for a Minecraft server. Players speak Thai or English; ")
          .append("their words come from speech-to-text and may contain spelling mistakes, so guess the intended command.\n")
          .append("Respond with exactly ONE JSON object and nothing else (no markdown, no explanation):\n")
          .append("{\"action\": string, \"params\": object, \"reply\": string or null}\n\n")
          .append("Allowed actions (never invent other actions):\n");
        for (Action a : ACTIONS.values()) {
            sb.append("- ").append(a.name()).append(": ").append(a.description())
              .append(". params: ").append(a.paramsHint());
            if (!a.examples().isEmpty()) sb.append(". examples: ").append(String.join(" / ", a.examples()));
            sb.append('\n');
        }
        sb.append("\nRules:\n")
          .append("- For a command, set reply to null.\n")
          .append("- If the player is just chatting or asks something not covered, use action \"chat\" and write a short friendly reply ")
          .append("(max 2 sentences) in the same language as the player.\n")
          .append("- If you cannot tell what they want, use \"unknown\".\n")
          .append("- Persona for chat replies: ").append(GrokConfig.PERSONA.get()).append("\n\n")
          .append("Examples:\n")
          .append("สเตตัส -> {\"action\":\"show_status\",\"params\":{},\"reply\":null}\n")
          .append("ทำให้เป็นกลางวันหน่อย -> {\"action\":\"set_time\",\"params\":{\"value\":\"day\"},\"reply\":null}\n")
          .append("ขอฝนตก -> {\"action\":\"set_weather\",\"params\":{\"value\":\"rain\"},\"reply\":null}\n")
          .append("สวัสดี Grok -> {\"action\":\"chat\",\"params\":{},\"reply\":\"สวัสดีครับ มีอะไรให้ช่วยไหม\"}\n")
          .append("อืมมม -> {\"action\":\"unknown\",\"params\":{},\"reply\":null}\n");
        return sb.toString();
    }

    /** รันคำสั่ง (ต้องเรียกบนเธรดหลักของเซิร์ฟเวอร์) */
    public static void execute(ServerPlayer player, GrokClient.GrokResponse res) {
        Action action = ACTIONS.get(res.action());
        if (action == null) {
            ReplyManager.sendKey(player, "unknown");
            return;
        }
        if (action.name().equals("chat")) {
            String reply = sanitize(res.reply());
            if (reply.isEmpty()) ReplyManager.sendKey(player, "unknown");
            else ReplyManager.send(player, reply);
            return;
        }
        if (action.worldAction() && !player.hasPermissions(GrokConfig.WORLD_ACTION_PERMISSION_LEVEL.get())) {
            ReplyManager.sendKey(player, "no_permission");
            return;
        }
        String key;
        try {
            key = action.handler().run(player, res.params());
        } catch (Exception e) {
            key = null;
        }
        ReplyManager.sendKey(player, key == null ? "invalid_params" : key);
    }

    private static String str(JsonObject o, String key) {
        try {
            return o.has(key) ? o.get(key).getAsString().trim().toLowerCase() : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** ตัดโค้ดสี/อักขระควบคุม และจำกัดความยาวข้อความจาก AI */
    static String sanitize(String s) {
        if (s == null) return "";
        String clean = s.replaceAll("§.", "").replaceAll("[\\p{Cntrl}&&[^\n]]", "").replace('\n', ' ').trim();
        return clean.length() > 220 ? clean.substring(0, 220) + "..." : clean;
    }

    private CommandRegistry() {}
}
