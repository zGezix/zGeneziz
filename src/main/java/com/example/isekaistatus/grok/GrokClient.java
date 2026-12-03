package com.example.isekaistatus.grok;

import com.example.isekaistatus.config.GrokConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** เรียก Grok / Groq / OpenAI-compatible chat completions แบบ async (ไม่บล็อกเธรดเกม) */
public final class GrokClient {
    static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public record GrokResponse(String action, JsonObject params, String reply) {
        public static GrokResponse unknown() {
            return new GrokResponse("unknown", new JsonObject(), null);
        }
    }

    public static class AiException extends RuntimeException {
        public final int status;
        public AiException(int status, String msg) {
            super("HTTP " + status + ": " + msg);
            this.status = status;
        }
    }

    public static CompletableFuture<GrokResponse> interpret(String systemPrompt, String userText) {
        JsonObject body = new JsonObject();
        body.addProperty("model", GrokConfig.MODEL.get());
        body.addProperty("temperature", 0.2);
        body.addProperty("max_tokens", GrokConfig.MAX_TOKENS.get());
        String effort = GrokConfig.REASONING_EFFORT.get();
        if (effort != null && !effort.isBlank()) body.addProperty("reasoning_effort", effort.trim());
        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userText));
        body.add("messages", messages);
        if (GrokConfig.JSON_MODE.get()) {
            JsonObject fmt = new JsonObject();
            fmt.addProperty("type", "json_object");
            body.add("response_format", fmt);
        }

        HttpRequest req = HttpRequest.newBuilder(URI.create(trimSlash(GrokConfig.BASE_URL.get()) + "/chat/completions"))
                .timeout(Duration.ofSeconds(GrokConfig.TIMEOUT_SECONDS.get()))
                .header("Authorization", "Bearer " + GrokConfig.API_KEY.get())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenApply(resp -> {
            if (resp.statusCode() / 100 != 2) throw new AiException(resp.statusCode(), shorten(resp.body()));
            JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
            JsonObject msg = json.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message");
            JsonElement c = msg.get("content");
            String content = (c == null || c.isJsonNull()) ? "" : c.getAsString();
            return parse(content);
        });
    }

    /** แปลงข้อความจาก AI เป็นคำสั่ง — ถ้า parse ไม่ได้ให้เป็น unknown */
    public static GrokResponse parse(String content) {
        try {
            String s = content.trim();
            int start = s.indexOf('{'), end = s.lastIndexOf('}');
            if (start < 0 || end <= start) return GrokResponse.unknown();
            JsonObject o = JsonParser.parseString(s.substring(start, end + 1)).getAsJsonObject();
            String action = o.has("action") && o.get("action").isJsonPrimitive() ? o.get("action").getAsString().trim().toLowerCase() : "unknown";
            JsonObject params = o.has("params") && o.get("params").isJsonObject() ? o.getAsJsonObject("params") : new JsonObject();
            String reply = null;
            JsonElement r = o.get("reply");
            if (r != null && r.isJsonPrimitive()) reply = r.getAsString();
            return new GrokResponse(action, params, reply);
        } catch (Exception e) {
            return GrokResponse.unknown();
        }
    }

    private static JsonObject message(String role, String content) {
        JsonObject m = new JsonObject();
        m.addProperty("role", role);
        m.addProperty("content", content);
        return m;
    }

    static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    static String shorten(String s) {
        return s == null ? "" : (s.length() > 300 ? s.substring(0, 300) + "..." : s);
    }

    private GrokClient() {}
}
