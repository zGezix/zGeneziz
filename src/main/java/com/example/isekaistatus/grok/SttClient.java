package com.example.isekaistatus.grok;

import java.util.concurrent.CompletableFuture;

/**
 * ตัวถอดเสียงเป็นข้อความ — ทำเป็น interface เพื่อสลับวิธีได้
 * ค่าเริ่มต้นคือ {@link OpenAiSttClient} ซึ่งใช้ได้กับ Groq, OpenAI และเซิร์ฟเวอร์ Whisper ในเครื่องที่เป็นแบบ OpenAI-compatible
 */
public interface SttClient {
    /**
     * @param wav      ไฟล์ WAV (PCM 16-bit mono)
     * @param language รหัสภาษา เช่น "th", "en" หรือว่าง = ตรวจเอง
     */
    CompletableFuture<String> transcribe(byte[] wav, String language);
}
