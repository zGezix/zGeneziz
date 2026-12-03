package com.example.isekaistatus.grok;

import com.example.isekaistatus.config.GrokConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** POST {base_url}/audio/transcriptions (multipart) — รูปแบบเดียวกับ OpenAI Whisper API */
public final class OpenAiSttClient implements SttClient {

    @Override
    public CompletableFuture<String> transcribe(byte[] wav, String language) {
        String boundary = "----isekai" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream(wav.length + 1024);
        field(out, boundary, "model", GrokConfig.STT_MODEL.get());
        field(out, boundary, "response_format", "json");
        field(out, boundary, "temperature", "0");
        if (language != null && !language.isBlank()) field(out, boundary, "language", language);
        write(out, "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"speech.wav\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n");
        out.writeBytes(wav);
        write(out, "\r\n--" + boundary + "--\r\n");

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(GrokClient.trimSlash(GrokConfig.STT_BASE_URL.get()) + "/audio/transcriptions"))
                .timeout(Duration.ofSeconds(GrokConfig.TIMEOUT_SECONDS.get()))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()));
        String key = GrokConfig.sttApiKey();
        if (key != null && !key.isBlank()) req.header("Authorization", "Bearer " + key);

        return GrokClient.HTTP.sendAsync(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenApply(resp -> {
            if (resp.statusCode() / 100 != 2) throw new GrokClient.AiException(resp.statusCode(), GrokClient.shorten(resp.body()));
            String body = resp.body().trim();
            if (body.startsWith("{")) {
                JsonObject o = JsonParser.parseString(body).getAsJsonObject();
                return o.has("text") ? o.get("text").getAsString().trim() : "";
            }
            return body; // บางเซิร์ฟเวอร์ตอบเป็น text ล้วน
        });
    }

    private static void field(ByteArrayOutputStream out, String boundary, String name, String value) {
        write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
    }

    private static void write(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
    }
}
