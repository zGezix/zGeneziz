=== Isekai Status Mod v2.0 (Forge 1.20.1) ===
ผู้สร้าง: ธนพัฒน์ พรมวิขัย (Thanapat) — Thanapatm27@gmail.com

มีอะไรใหม่
1) หน้าต่าง STATUS แบบ SAO
   - กด K เปิด/ปิด → เด้งออกทางขวาของจอ (ไม่บังกลางจอ) เดิน/สู้ได้ขณะเปิด
   - แอนิเมชันเปิด: จุดเล็ก → ยืดซ้าย-ขวาเป็นเส้น → ยืดขึ้น-ลงเป็นหน้าต่าง → ข้อความค่อยๆ ขึ้น (ปิด = เล่นย้อนกลับ)
   - ดูอย่างเดียว ไม่มีปุ่มอัปเกรดแล้ว แสดงค่าจริงของตัวละคร: ชื่อ, LV (เลเวล XP), HP, FOOD, EXP, ATK, DEF, SPD, TEAM, WORLD, POS
   - ผู้เล่นที่เคยอัป STR/VIT/AGI จากเวอร์ชันเก่า: ค่าพลังจะถูกรีเซ็ตกลับเป็นค่าปกติอัตโนมัติ 1 ครั้งตอนเข้าเกม

2) คริสตัลจุดเกิด 4 โลก (แท็บ creative "คริสตัลจุดเกิดต่างโลก")
   - โลกไซเบอร์: แท่งเหล็กใหญ่ เศษเหล็กแหลมลอยรอบ (ห่างไม่เกิน ~3 บล็อก) ลายขีดพลังงานหลากสีวิ่ง
   - โลกแฟนตาซี: คริสตัลม่วง-ชมพูหมุนช้าๆ มีคริสตัลเล็กโคจร
   - โลกเทพ/ปีศาจ: คริสตัลแดงเลือด หนามแหลม วงออร่ามืดหมุน ควัน/ละอองแดง เสียงวิญญาณเป็นระยะ
   - โลกมอนสเตอร์: ศิลาหินมีอักขระโบราณเรืองแสงทั้ง 4 ด้าน
   - คลิกขวา: OP เลือกทีม (จาก /team) ได้สูงสุด 5 ทีมต่อจุด / คนทั่วไปดูได้อย่างเดียวว่าเป็นจุดของทีมไหน
   - ขุดไม่ได้ ยกเว้นโหมด creative — ทุบแล้วจุดเกิดนั้นหายไป
   - ตาย → ไม่มีหน้าจอตาย กลายเป็น spectator 5 วิ → เกิดข้างคริสตัลของทีม (ของดรอปตามปกติ ยกเว้นเปิด keepInventory)
   - ผู้เล่นที่ไม่มีทีม หรือทีมไม่มีคริสตัล → ตายแบบปกติของ Minecraft

3) สั่งเกมด้วยเสียงผ่าน Grok (ใช้ได้เฉพาะ OP)
   - กดปุ่มค้าง + พูด → ถอดเสียง (Whisper) → AI ตีความเป็น JSON → รันเฉพาะคำสั่งใน whitelist → "Grok: ..."
   - เสียงนี้ไม่ถูกส่งให้ผู้เล่นคนอื่นได้ยิน
   - คำสั่งเริ่มต้น: show_status, set_time (day/night), set_weather (clear/rain/thunder), chat, unknown
   - Grok อ่านคำตอบออกเสียงด้วยเสียงที่ติดตั้งใน Windows ได้ (เช่น เสียงไทย Pattara)

--------------------------------------------------
วิธีคอมไพล์ (เหมือนเดิม)
1. ติดตั้ง JDK 17 แล้วเปิดโฟลเดอร์นี้ใน IntelliJ IDEA (หรือใช้ Gradle 8.x)
2. รัน: gradle build   (IntelliJ: Tasks -> build -> build)
3. ไฟล์ mod อยู่ที่ build/libs/isekaistatus-2.0.0.jar
   *ครั้งแรกจะดาวน์โหลด Plasmo Voice API จาก repo.plasmoverse.com ด้วย ต้องต่อเน็ต

ติดตั้ง
- ใส่ isekaistatus-2.0.0.jar ในโฟลเดอร์ mods ของ "ทั้งเซิร์ฟเวอร์และเครื่องผู้เล่นทุกคน"
- ใส่ Plasmo Voice (Forge 1.20.1, ทดสอบกับ API 2.1.17) ทั้งสองฝั่ง ถ้าอยากสั่งด้วยเสียง
  (ไม่มี Plasmo Voice ก็เล่นได้ ใช้ /grok <ข้อความ> แทน)
- คัดลอก config-ready/isekaistatus-common.toml ไปไว้ที่ <เซิร์ฟเวอร์>/config/  (ไฟล์นี้มี API key ห้ามแชร์)
  เล่นคนเดียว: วางที่ .minecraft/config/

--------------------------------------------------
วิธีทดสอบ
[คริสตัล]
1. /team add แดง   /team join แดง <ชื่อคุณ>
2. หยิบคริสตัลจากแท็บ creative วาง → คลิกขวา → กดเลือกทีม "แดง"
3. /gamemode survival แล้ว /kill → ควรเป็น spectator 5 วิ แล้วเกิดข้างคริสตัล

[Grok แบบพิมพ์ — เฟส 0]
1. ต้องเป็น OP
2. พิมพ์  /grok สเตตัส   → แชทขึ้น "Grok: กำลังแสดงหน้าต่างสถานะ" และหน้าต่างเด้งออกด้านขวา
3. /grok ขอกลางคืน   /grok หยุดฝนที   /grok สวัสดี

[Grok แบบเสียง — เฟส 1]
1. กด V (ตั้งค่า Plasmo Voice) → แท็บ Activation/ปุ่มลัด → ตั้งปุ่มให้ "Grok (สั่งด้วยเสียง)" เป็น Push-to-Talk
2. กดปุ่มค้าง → action bar ขึ้น "● กำลังฟัง..." → พูด "สเตตัส" → ปล่อยปุ่ม
3. ทั้งเวลาพูดสูงสุด (10 วิ) และเสียงสั้นสุด (0.3 วิ) แก้ได้ใน [voice]

[เสียงพูดของ Windows]
- พิมพ์ /grokvoice list ในเกม เพื่อดูรายชื่อเสียงในเครื่อง
- /grokvoice test สวัสดีครับ เพื่อลองฟัง
- ตั้งชื่อเสียงใน config/isekaistatus-client.toml → [tts] voice = "Pattara" (หรือ "th-TH")
- ถ้าไม่มีเสียงไทย: Windows Settings > Time & language > Language > Thai > Options > ติดตั้ง Speech / Text-to-speech
- ปิดเสียงพูด: [tts] enabled = false

--------------------------------------------------
เพิ่มคำสั่งใหม่
เปิด grok/CommandRegistry.java → เพิ่ม register(new Action(...)) แบบเดียวกับ set_weather
แล้วเพิ่มข้อความตอบกลับใน [replies] ของ config → ชื่อ action/คำอธิบาย/ตัวอย่างจะถูกใส่ใน prompt ให้เองอัตโนมัติ

--------------------------------------------------
จุดที่ควรเช็กกับเอกสาร Plasmo Voice (ตามเวอร์ชันที่ติดตั้ง)
โค้ดเขียนตามซอร์สจริงของ Plasmo Voice tag 2.1.17 แต่ยังคอมไพล์ทดสอบไม่ได้ ถ้าใช้เวอร์ชันอื่นให้เช็ก:
- gradle.properties → plasmo_voice_version ให้ตรงกับที่ติดตั้ง
- ServerActivationManager.createBuilder(addon, name, translation, icon, permission, weight)
- ServerActivation.onPlayerActivationStart / onPlayerActivation / onPlayerActivationEnd และ Result.HANDLED
- PlayerAudioPacket.getSequenceNumber() / getData()
- VoicePlayer.getInstance().getUuid()   (มาจาก slib)
- su.plo.slib.api.permission.PermissionDefault.OP
- PlasmoVoiceServer.createOpusDecoder(false), getDefaultEncryption(), getConfig().voice().sampleRate()
- เอกสาร: https://plasmovoice.com/docs/api/   และ  https://dokka.plasmovoice.com
