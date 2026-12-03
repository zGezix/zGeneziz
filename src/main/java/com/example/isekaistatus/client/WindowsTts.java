package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.config.ClientSettings;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * อ่านข้อความออกเสียงด้วยเสียงที่ติดตั้งใน Windows ผ่าน PowerShell
 * ข้อความถูกส่งทาง environment variable (ไม่ได้ต่อเข้าไปในสคริปต์) จึงไม่มีปัญหาเรื่องอักขระพิเศษ
 */
public final class WindowsTts {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "IsekaiStatus-TTS");
        th.setDaemon(true);
        return th;
    });
    private static final AtomicInteger QUEUED = new AtomicInteger();

    // เสียงแบบใหม่ (OneCore / Windows.Media) — เสียงไทยจาก Language pack อยู่ในกลุ่มนี้
    private static final String ONECORE_SCRIPT = String.join("\n",
            "$ErrorActionPreference = 'Stop'",
            "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
            "$null = [Windows.Media.SpeechSynthesis.SpeechSynthesizer,Windows.Media.SpeechSynthesis,ContentType=WindowsRuntime]",
            "$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1",
            "$synth = New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer",
            "$want = $env:ISEKAI_TTS_VOICE",
            "if ($want) { $v = [Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | Where-Object { $_.DisplayName -like \"*$want*\" -or $_.Language -like \"$want*\" } | Select-Object -First 1; if ($v) { $synth.Voice = $v } }",
            "try { $synth.Options.SpeakingRate = [double]::Parse($env:ISEKAI_TTS_RATE, [Globalization.CultureInfo]::InvariantCulture) } catch {}",
            "$op = $synth.SynthesizeTextToStreamAsync($env:ISEKAI_TTS_TEXT)",
            "$task = $asTask.MakeGenericMethod([Windows.Media.SpeechSynthesis.SpeechSynthesisStream]).Invoke($null, @($op))",
            "$null = $task.Wait(-1)",
            "$s = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($task.Result)",
            "$ms = New-Object System.IO.MemoryStream",
            "$s.CopyTo($ms); $ms.Position = 0",
            "(New-Object System.Media.SoundPlayer($ms)).PlaySync()");

    // เสียง SAPI5 แบบเก่า
    private static final String SAPI_SCRIPT = String.join("\n",
            "Add-Type -AssemblyName System.Speech",
            "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer",
            "$want = $env:ISEKAI_TTS_VOICE",
            "if ($want) { $v = $s.GetInstalledVoices() | ForEach-Object { $_.VoiceInfo } | Where-Object { $_.Name -like \"*$want*\" -or $_.Culture.Name -like \"$want*\" } | Select-Object -First 1; if ($v) { $s.SelectVoice($v.Name) } }",
            "$s.Speak($env:ISEKAI_TTS_TEXT)");

    private static final String LIST_SCRIPT = String.join("\n",
            "[Console]::OutputEncoding = [Text.Encoding]::UTF8",
            "Write-Output '== ONECORE =='",
            "try { Add-Type -AssemblyName System.Runtime.WindowsRuntime; $null = [Windows.Media.SpeechSynthesis.SpeechSynthesizer,Windows.Media.SpeechSynthesis,ContentType=WindowsRuntime];",
            "  [Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | ForEach-Object { '  ' + $_.DisplayName + ' (' + $_.Language + ')' } } catch { '  (ใช้ไม่ได้)' }",
            "Write-Output '== SAPI =='",
            "try { Add-Type -AssemblyName System.Speech; (New-Object System.Speech.Synthesis.SpeechSynthesizer).GetInstalledVoices() | ForEach-Object { '  ' + $_.VoiceInfo.Name + ' (' + $_.VoiceInfo.Culture.Name + ')' } } catch { '  (ใช้ไม่ได้)' }");

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public static void speak(String text) {
        if (!isWindows() || text == null || text.isBlank()) return;
        if (QUEUED.get() >= 3) return; // อย่าให้ค้างคิวยาว
        String clean = text.replaceAll("§.", "").trim();
        String script = ClientSettings.TTS_ENGINE.get() == ClientSettings.TtsEngine.SAPI ? SAPI_SCRIPT : ONECORE_SCRIPT;
        String voice = ClientSettings.TTS_VOICE.get();
        String rate = String.valueOf(ClientSettings.TTS_RATE.get());
        QUEUED.incrementAndGet();
        EXEC.submit(() -> {
            try {
                run(script, clean, voice, rate, null);
            } finally {
                QUEUED.decrementAndGet();
            }
        });
    }

    public static void listVoices(Consumer<String> out) {
        if (!isWindows()) {
            out.accept("§cใช้ได้เฉพาะบน Windows");
            return;
        }
        EXEC.submit(() -> run(LIST_SCRIPT, "", "", "1.0", out));
    }

    private static void run(String script, String text, String voice, String rate, Consumer<String> out) {
        try {
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-EncodedCommand", encoded);
            pb.environment().put("ISEKAI_TTS_TEXT", text);
            pb.environment().put("ISEKAI_TTS_VOICE", voice == null ? "" : voice);
            pb.environment().put("ISEKAI_TTS_RATE", rate);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (out != null) out.accept(line);
                    else if (!line.isBlank()) IsekaiStatusMod.LOGGER.debug("[TTS] {}", line);
                }
            }
            p.waitFor();
        } catch (Exception e) {
            IsekaiStatusMod.LOGGER.warn("[IsekaiStatus] Windows TTS failed: {}", e.toString());
            if (out != null) out.accept("§cเรียก PowerShell ไม่ได้: " + e.getMessage());
        }
    }

    private WindowsTts() {}
}
