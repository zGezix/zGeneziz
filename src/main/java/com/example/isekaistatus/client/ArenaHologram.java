package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ArenaPlayersS2CPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ป้ายโฮโลแกรมลอยสูงเหนือกลางสนามประลอง แบบเกมต่อสู้ (ซ้าย VS ขวา) ธีมฟ้า-น้ำเงิน
 * ทุกคนเห็น ทั้งคนในสนามและคนดูข้างนอก
 * การ์ดนักสู้: รูปหน้า + ชื่อ + ป้ายเลเวล + หลอดเลือด 12 ช่อง (เขียว→แดง) + แถบขาวค้างตอนโดนตี
 * นักสู้เข้าสนาม: การ์ดลอยขึ้น + หลอดเลือดค่อยๆ เติม
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = Dist.CLIENT)
public final class ArenaHologram {
    private static final int SEGMENTS = 12;
    private static final int FULL = LightTexture.FULL_BRIGHT;
    private static final float CARD_W = 176, CARD_H = 48, GAP = 34;

    // ธีมฟ้า-น้ำเงิน
    private static final int NAVY = 0x0B2545, PANEL = 0x13315C, SKY = 0x4FC3F7, ICE = 0xB8ECFF, DEEP = 0x061A33;

    private static final class FighterState {
        long enterAt = System.currentTimeMillis();
        float shown = 0f, chip = 0f;
        long lastFrame = System.currentTimeMillis();
    }

    private static List<ArenaPlayersS2CPacket.ArenaView> arenas = new ArrayList<>();
    private static final Map<UUID, FighterState> STATES = new HashMap<>();
    private static final Map<String, Long> ARENA_APPEAR = new HashMap<>();

    public static void update(List<ArenaPlayersS2CPacket.ArenaView> list) {
        arenas = list;
        Map<UUID, FighterState> keep = new HashMap<>();
        for (ArenaPlayersS2CPacket.ArenaView a : list) {
            ARENA_APPEAR.putIfAbsent(a.name(), System.currentTimeMillis());
            for (ArenaPlayersS2CPacket.Fighter f : a.fighters()) {
                FighterState s = STATES.get(f.id());
                keep.put(f.id(), s != null ? s : new FighterState());
            }
        }
        STATES.clear();
        STATES.putAll(keep);
        ARENA_APPEAR.keySet().removeIf(n -> list.stream().noneMatch(a -> a.name().equals(n)));
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || arenas.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String dim = mc.level.dimension().location().toString();
        Camera cam = event.getCamera();
        Vec3 cp = cam.getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        long now = System.currentTimeMillis();

        for (ArenaPlayersS2CPacket.ArenaView a : arenas) {
            if (!a.dimension().equals(dim) || a.fighters().isEmpty()) continue;
            double dist = cp.distanceTo(new Vec3(a.x(), a.y(), a.z()));
            if (dist > 256) continue;

            float appear = easeOut((now - ARENA_APPEAR.getOrDefault(a.name(), now)) / 700f);
            float worldWidth = Mth.clamp(a.width() * 0.9f, 7f, 34f);
            float totalW = CARD_W * 2 + GAP;
            float s = worldWidth / totalW;

            ps.pushPose();
            ps.translate(a.x() - cp.x, a.y() - cp.y + Mth.lerp(appear, -2.5f, 0f), a.z() - cp.z);
            ps.mulPose(cam.rotation());
            ps.scale(-s, -s, s);
            drawBoard(ps, buf, mc.font, a, appear, now);
            ps.popPose();
        }
        buf.endBatch();
    }

    private static void drawBoard(PoseStack ps, MultiBufferSource buf, Font font, ArenaPlayersS2CPacket.ArenaView a, float appear, long now) {
        List<ArenaPlayersS2CPacket.Fighter> f = a.fighters();
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RenderType.textBackground());

        // ชื่อสนาม + เส้นเชื่อม VS ตรงกลาง
        float half = GAP / 2f;
        rect(vc, m, -half - 2, -2, half + 2, 2, 0, argb(0.9f * appear, SKY));
        rect(vc, m, -14, -14, 14, 14, -0.2f, argb(0.95f * appear, NAVY));
        rectOutline(vc, m, -14, -14, 14, 14, -0.4f, 1.5f, argb(appear, SKY));

        int rows = (f.size() + 1) / 2;
        for (int i = 0; i < Math.max(2, f.size()); i++) {
            boolean left = i % 2 == 0;
            int row = i / 2;
            float cx = left ? -(half + CARD_W / 2f) : (half + CARD_W / 2f);
            float cy = row * (CARD_H + 8) - (row > 0 ? 0 : 0);
            if (i < f.size()) {
                card(ps, buf, font, f.get(i), cx, cy, left, appear, now);
            } else {
                // ยังไม่มีคู่ต่อสู้
                VertexConsumer v2 = buf.getBuffer(RenderType.textBackground());
                rect(v2, ps.last().pose(), cx - CARD_W / 2, cy - CARD_H / 2, cx + CARD_W / 2, cy + CARD_H / 2, 0, argb(0.55f * appear, NAVY));
                rectOutline(v2, ps.last().pose(), cx - CARD_W / 2, cy - CARD_H / 2, cx + CARD_W / 2, cy + CARD_H / 2, -0.2f, 1f, argb(0.6f * appear, SKY));
                text(ps, buf, font, "รอผู้ท้าชิง...", cx, cy - 4, true, argb(appear, ICE));
            }
        }

        if (appear > 0.15f) {
            text(ps, buf, font, "§lVS", 0, -4, true, argb(appear, 0xFFFFFF));
            text(ps, buf, font, "⚔ " + a.name() + " ⚔", 0, -CARD_H / 2 - 14, true, argb(appear, ICE));
        }
    }

    private static void card(PoseStack ps, MultiBufferSource buf, Font font, ArenaPlayersS2CPacket.Fighter f,
                             float cx, float cy, boolean left, float boardAppear, long now) {
        FighterState st = STATES.computeIfAbsent(f.id(), k -> new FighterState());
        float appear = boardAppear * easeOut((now - st.enterAt) / 550f);
        if (appear <= 0.02f) return;

        float ratio = Mth.clamp(f.health() / Math.max(1f, f.maxHealth()), 0f, 1f);
        float dt = Math.min(0.1f, (now - st.lastFrame) / 1000f);
        st.lastFrame = now;
        float fill = easeOut(Mth.clamp((now - st.enterAt - 200) / 700f, 0f, 1f));
        st.shown += (ratio * fill - st.shown) * Math.min(1f, dt * 12f);
        if (st.chip < st.shown) st.chip = st.shown;
        else st.chip += (st.shown - st.chip) * Math.min(1f, dt * 2.5f);

        ps.pushPose();
        ps.translate(cx, cy + (1f - appear) * 14f, 0);
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RenderType.textBackground());
        float w2 = CARD_W / 2f, h2 = CARD_H / 2f;

        // กรอบการ์ด
        rect(vc, m, -w2 - 2, -h2 - 2, w2 + 2, h2 + 2, 0, argb(0.95f * appear, DEEP));
        rect(vc, m, -w2, -h2, w2, h2, -0.2f, argb(0.95f * appear, PANEL));
        rectOutline(vc, m, -w2, -h2, w2, h2, -0.4f, 1.2f, argb(appear, SKY));
        // ขีดตกแต่งแบบในภาพตัวอย่าง
        float dir = left ? 1 : -1;
        rect(vc, m, Math.min(dir * (w2 - 50), dir * (w2 + 2)), -h2 - 5, Math.max(dir * (w2 - 50), dir * (w2 + 2)), -h2 - 2, -0.2f, argb(appear, SKY));
        rect(vc, m, Math.min(-dir * (w2 - 40), -dir * (w2 - 90)), h2 + 2, Math.max(-dir * (w2 - 40), -dir * (w2 - 90)), h2 + 5, -0.2f, argb(appear, SKY));

        // ช่องรูปหน้า
        float fx = left ? -w2 + 6 : w2 - 6 - 30;
        rect(vc, m, fx - 1.5f, -15.5f, fx + 31.5f, 15.5f, -0.6f, argb(appear, SKY));
        rect(vc, m, fx, -14, fx + 30, 14, -0.8f, argb(appear, NAVY));

        // หลอดเลือด: หลอดเดียวยาวต่อเนื่อง (ฝั่งขวาเติมจากขวาไปซ้าย หันเข้าหากันแบบเกมต่อสู้)
        float bx0 = left ? -w2 + 44 : -w2 + 8, bx1 = left ? w2 - 8 : w2 - 44, by0 = -3, by1 = 7;
        rect(vc, m, bx0 - 2, by0 - 2, bx1 + 2, by1 + 2, -0.6f, argb(appear, SKY));
        rect(vc, m, bx0 - 1, by0 - 1, bx1 + 1, by1 + 1, -0.8f, argb(appear, DEEP));
        float bw = bx1 - bx0;
        int col = gradient(1f - st.shown);                 // เลือดเยอะ = เขียว, น้อย = แดง
        float chipW = bw * st.chip, fillW = bw * st.shown;
        if (left) {
            rect(vc, m, bx0, by0, bx0 + chipW, by1, -1.0f, argb(0.85f * appear, 0xFFFFFF));
            rect(vc, m, bx0, by0, bx0 + fillW, by1, -1.2f, argb(appear, col));
            rect(vc, m, bx0, by0, bx0 + fillW, by0 + 3, -1.4f, argb(0.35f * appear, 0xFFFFFF));
        } else {
            rect(vc, m, bx1 - chipW, by0, bx1, by1, -1.0f, argb(0.85f * appear, 0xFFFFFF));
            rect(vc, m, bx1 - fillW, by0, bx1, by1, -1.2f, argb(appear, col));
            rect(vc, m, bx1 - fillW, by0, bx1, by0 + 3, -1.4f, argb(0.35f * appear, 0xFFFFFF));
        }
        // ขีดแบ่งทุก 25%
        for (int q = 1; q < 4; q++) {
            float tx = bx0 + bw * q / 4f;
            rect(vc, m, tx - 0.4f, by0, tx + 0.4f, by1, -1.6f, argb(0.35f * appear, DEEP));
        }

        // ป้ายเลเวล
        float bcx = left ? fx + 28 : fx + 2, bcy = 13;
        circle(vc, m, bcx, bcy, 7.5f, -1.0f, argb(appear, SKY));
        circle(vc, m, bcx, bcy, 6f, -1.2f, argb(appear, 0x1E5A96));

        // รูปหน้าผู้เล่น
        ResourceLocation skin = skinOf(f.id());
        VertexConsumer face = buf.getBuffer(RenderType.entityTranslucent(skin));
        int fc = argb(appear, 0xFFFFFF);
        texRect(face, ps, fx + 1, -13, fx + 29, 13, -1.0f, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, fc);
        texRect(face, ps, fx + 0.5f, -13.5f, fx + 29.5f, 13.5f, -1.2f, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, fc);

        // ข้อความ: ชื่ออยู่บรรทัดบน, ตัวเลขเลือดอยู่ใต้หลอด — ไม่ทับกัน
        if (appear > 0.15f) {
            float maxName = bw;
            String name = f.name();
            if (font.width(name) > maxName) name = font.plainSubstrByWidth(name, (int) maxName - 8) + "..";
            String hp = formatHp(f.health()) + " / " + formatHp(f.maxHealth());
            int hpCol = ratio > 0.5f ? 0x7CFC8A : ratio > 0.25f ? 0xFFC14D : 0xFF5A5A;
            float nameY = -17, hpY = 10;
            if (left) {
                text(ps, buf, font, name, bx0, nameY, false, argb(appear, 0xFFFFFF));
                text(ps, buf, font, hp, bx1 - font.width(hp), hpY, false, argb(appear, hpCol));
            } else {
                text(ps, buf, font, name, bx1 - font.width(name), nameY, false, argb(appear, 0xFFFFFF));
                text(ps, buf, font, hp, bx0, hpY, false, argb(appear, hpCol));
            }
            String lv = String.valueOf(Math.min(f.level(), 999));
            ps.pushPose();
            float lvScale = lv.length() > 2 ? 0.55f : 0.75f;
            ps.translate(bcx, bcy, -1.4f);
            ps.scale(lvScale, lvScale, 1f);
            text(ps, buf, font, lv, 0, -4f, true, argb(appear, 0xFFFFFF));
            ps.popPose();
        }
        ps.popPose();
    }

    private static String formatHp(float v) {
        if (v >= 10000) return String.format(java.util.Locale.ROOT, "%.1fk", v / 1000f);
        return String.valueOf(Math.round(v));
    }

    private static void drawFill(VertexConsumer vc, Matrix4f m, float sx0, float sx1, float by0, float by1,
                                 float value, float segStart, float segEnd, boolean left, float z, int argb) {
        if (value <= segStart) return;
        float f = Mth.clamp((value - segStart) / (segEnd - segStart), 0f, 1f);
        if (left) rect(vc, m, sx0, by0, sx0 + (sx1 - sx0) * f, by1, z, argb);
        else rect(vc, m, sx1 - (sx1 - sx0) * f, by0, sx1, by1, z, argb);
    }

    private static ResourceLocation skinOf(UUID id) {
        var conn = Minecraft.getInstance().getConnection();
        PlayerInfo info = conn != null ? conn.getPlayerInfo(id) : null;
        return info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(id);
    }

    private static void text(PoseStack ps, MultiBufferSource buf, Font font, String s, float x, float y, boolean centered, int argb) {
        ps.pushPose();
        ps.translate(0, 0, -1.6f);
        float tx = centered ? x - font.width(s) / 2f : x;
        font.drawInBatch(s, tx, y, argb, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, FULL);
        ps.popPose();
    }

    // ---------- helpers ----------
    private static int argb(float alpha, int rgb) {
        return (Mth.clamp((int) (alpha * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static int gradient(float t) {
        int[] stops = {0x3DD44A, 0x9BE03A, 0xF2D43A, 0xF28B2A, 0xE0322E};
        float x = t * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) x);
        return lerpColor(stops[i], stops[i + 1], x - i);
    }

    private static int lerpColor(int c1, int c2, float t) {
        int r = (int) Mth.lerp(t, (c1 >> 16) & 255, (c2 >> 16) & 255);
        int g = (int) Mth.lerp(t, (c1 >> 8) & 255, (c2 >> 8) & 255);
        int b = (int) Mth.lerp(t, c1 & 255, c2 & 255);
        return (r << 16) | (g << 8) | b;
    }

    private static int darken(int c, float f) {
        return lerpColor(DEEP, c, f);
    }

    private static void rect(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb) {
        int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        vc.vertex(m, x0, y0, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x0, y1, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x1, y0, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x1, y0, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x1, y1, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x0, y1, z).color(r, g, b, a).uv2(FULL).endVertex();
        vc.vertex(m, x0, y0, z).color(r, g, b, a).uv2(FULL).endVertex();
    }

    private static void rectOutline(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, float t, int argb) {
        rect(vc, m, x0, y0, x1, y0 + t, z, argb);
        rect(vc, m, x0, y1 - t, x1, y1, z, argb);
        rect(vc, m, x0, y0, x0 + t, y1, z, argb);
        rect(vc, m, x1 - t, y0, x1, y1, z, argb);
    }

    private static void circle(VertexConsumer vc, Matrix4f m, float cx, float cy, float r, float z, int argb) {
        int segs = 16;
        int a = (argb >>> 24) & 255, rr = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2 / segs), a1 = (float) ((i + 1) * Math.PI * 2 / segs);
            float x0 = cx + Mth.cos(a0) * r, y0 = cy + Mth.sin(a0) * r, x1 = cx + Mth.cos(a1) * r, y1 = cy + Mth.sin(a1) * r;
            vc.vertex(m, cx, cy, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, x0, y0, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, x1, y1, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, cx, cy, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, cx, cy, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, x1, y1, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, x0, y0, z).color(rr, g, b, a).uv2(FULL).endVertex();
            vc.vertex(m, cx, cy, z).color(rr, g, b, a).uv2(FULL).endVertex();
        }
    }

    private static void texRect(VertexConsumer vc, PoseStack ps, float x0, float y0, float x1, float y1, float z,
                                float u0, float v0, float u1, float v1, int argb) {
        Matrix4f m = ps.last().pose();
        var n = ps.last().normal();
        int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        float[][] q = {{x0, y0, u0, v0}, {x0, y1, u0, v1}, {x1, y1, u1, v1}, {x1, y0, u1, v0}};
        for (int side = 0; side < 2; side++) {
            for (int k = 0; k < 4; k++) {
                float[] v = q[side == 0 ? k : 3 - k];
                vc.vertex(m, v[0], v[1], z).color(r, g, b, a).uv(v[2], v[3]).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(FULL).normal(n, 0, 0, -1).endVertex();
            }
        }
    }

    private ArenaHologram() {}
}
