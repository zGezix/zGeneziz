package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * โฮโลแกรมหลอดเลือดลอยเหนือหัวผู้เล่นที่อยู่ในสนามประลอง (ทุกคนเห็น — แบบดูคนสู้กันในโคลอสเซียม)
 * ดีไซน์: กรอบเทาอ่อน + ขอบฟ้า, รูปหน้า, ป้ายเลเวลวงกลม, หลอดเลือดแบบช่อง ไล่สีเขียว→แดง
 * เข้าสนาม: โฮโลแกรมลอยขึ้นจากหัว + หลอดเลือดค่อยๆ เติมขึ้น / ออกสนาม: จางหายลง
 */
@Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID, value = Dist.CLIENT)
public final class ArenaHologram {
    private static final int SEGMENTS = 12;
    private static final int FULL = LightTexture.FULL_BRIGHT;

    private static final class State {
        long enterAt = System.currentTimeMillis();
        long leaveAt = -1;
        int level;
        float shown = 0f;   // สัดส่วนเลือดที่แสดง (ไล่ตามค่าจริง)
        float chip = 0f;    // แถบสีขาวที่ค้างตอนโดนตี
        long lastFrame = System.currentTimeMillis();
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static void update(Map<UUID, Integer> players) {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Integer> e : players.entrySet()) {
            State s = STATES.get(e.getKey());
            if (s == null || s.leaveAt > 0) {
                s = new State();
                STATES.put(e.getKey(), s);
            }
            s.level = e.getValue();
        }
        Set<UUID> gone = new HashSet<>(STATES.keySet());
        gone.removeAll(players.keySet());
        for (UUID id : gone) {
            State s = STATES.get(id);
            if (s.leaveAt < 0) s.leaveAt = now;
        }
        STATES.entrySet().removeIf(en -> en.getValue().leaveAt > 0 && now - en.getValue().leaveAt > 600);
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Post event) {
        Player player = event.getEntity();
        State s = STATES.get(player.getUUID());
        if (s == null || !(player instanceof AbstractClientPlayer cp)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player.isInvisibleTo(mc.player)) return;

        long now = System.currentTimeMillis();
        float appear = easeOut((now - s.enterAt) / 650f);
        if (s.leaveAt > 0) appear *= 1f - Mth.clamp((now - s.leaveAt) / 500f, 0f, 1f);
        if (appear <= 0.01f) return;

        // เลือดแบบลื่นๆ
        float ratio = Mth.clamp(player.getHealth() / Math.max(1f, player.getMaxHealth()), 0f, 1f);
        float dt = Math.min(0.1f, (now - s.lastFrame) / 1000f);
        s.lastFrame = now;
        float fillDelay = Mth.clamp((now - s.enterAt - 250) / 700f, 0f, 1f); // ตอนเข้าสนามค่อยๆ เติม
        float targetShown = ratio * easeOut(fillDelay);
        s.shown += (targetShown - s.shown) * Math.min(1f, dt * 12f);
        if (s.chip < s.shown) s.chip = s.shown;
        else s.chip += (s.shown - s.chip) * Math.min(1f, dt * 2.5f);

        PoseStack ps = event.getPoseStack();
        MultiBufferSource buf = event.getMultiBufferSource();
        ps.pushPose();
        float rise = Mth.lerp(appear, -0.3f, 0.0f);
        ps.translate(0.0, player.getBbHeight() + 0.75 + rise + (player.isCrouching() ? -0.2 : 0.0), 0.0);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        float sc = 0.025f * Mth.lerp(appear, 0.6f, 1f);
        ps.scale(-sc, -sc, sc);

        draw(ps, buf, mc.font, cp, s, ratio, appear);
        ps.popPose();
    }

    private static void draw(PoseStack ps, MultiBufferSource buf, Font font, AbstractClientPlayer p, State s, float ratio, float a) {
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RenderType.textBackground());

        // ---- กรอบหลัก (เทาอ่อน) + ขอบเข้ม ----
        rect(vc, m, -62, -16, 62, 16, 0, argb(0.92f * a, 0x5A6170));
        rect(vc, m, -61, -15, 61, 15, -0.2f, argb(0.95f * a, 0xD9DDE4));
        // ขีดฟ้าตกแต่ง (บนขวา / ล่างซ้าย) ตามดีไซน์
        rect(vc, m, -8, -19, 56, -16, -0.2f, argb(0.95f * a, 0x7FD6F0));
        rect(vc, m, -40, 16, 30, 19, -0.2f, argb(0.95f * a, 0x7FD6F0));
        rect(vc, m, 62, -8, 65, 8, -0.2f, argb(0.95f * a, 0x7FD6F0));
        rect(vc, m, -65, -8, -62, 8, -0.2f, argb(0.95f * a, 0x7FD6F0));

        // ---- ช่องรูปหน้า ----
        rect(vc, m, -57, -12, -33, 12, -0.4f, argb(a, 0x58C8E8));
        rect(vc, m, -56, -11, -34, 11, -0.6f, argb(a, 0x3A4252));

        // ---- หลอดเลือดแบบช่อง ----
        int bx0 = -28, bx1 = 56, by0 = -2, by1 = 9;
        rect(vc, m, bx0 - 2, by0 - 2, bx1 + 2, by1 + 2, -0.4f, argb(a, 0x1B2A4A));
        rect(vc, m, bx0 - 1, by0 - 1, bx1 + 1, by1 + 1, -0.6f, argb(a, 0x0E1730));
        float segW = (bx1 - bx0) / (float) SEGMENTS;
        for (int i = 0; i < SEGMENTS; i++) {
            float sx0 = bx0 + i * segW + 0.6f, sx1 = bx0 + (i + 1) * segW - 0.6f;
            float segStart = i / (float) SEGMENTS, segEnd = (i + 1) / (float) SEGMENTS;
            int col = gradient(i / (float) (SEGMENTS - 1));
            rect(vc, m, sx0, by0, sx1, by1, -0.8f, argb(a, darken(col, 0.25f)));          // ช่องว่าง (มืด)
            if (s.chip > segStart) {                                                         // แถบขาวค้างตอนโดนตี
                float f = Mth.clamp((s.chip - segStart) / (segEnd - segStart), 0f, 1f);
                rect(vc, m, sx0, by0, sx0 + (sx1 - sx0) * f, by1, -1.0f, argb(0.85f * a, 0xFFFFFF));
            }
            if (s.shown > segStart) {                                                        // ช่องที่มีเลือด
                float f = Mth.clamp((s.shown - segStart) / (segEnd - segStart), 0f, 1f);
                rect(vc, m, sx0, by0, sx0 + (sx1 - sx0) * f, by1, -1.2f, argb(a, col));
                rect(vc, m, sx0, by0, sx0 + (sx1 - sx0) * f, by0 + 2, -1.4f, argb(0.45f * a, 0xFFFFFF));
            }
        }

        // ---- ป้ายเลเวล (วงกลม) ----
        circle(vc, m, -36, 11, 7.5f, -1.0f, argb(a, 0x58C8E8));
        circle(vc, m, -36, 11, 6f, -1.2f, argb(a, 0x2B5C84));

        // ---- รูปหน้าผู้เล่น (skin ชั้นหน้า + ชั้นหมวก) ----
        VertexConsumer face = buf.getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation()));
        int fc = argb(a, 0xFFFFFF);
        texRect(face, ps, -55, -10, -35, 10, -0.8f, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, fc);
        texRect(face, ps, -55.5f, -10.5f, -34.5f, 10.5f, -1.0f, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, fc);

        // ---- ข้อความ ----
        if (a > 0.1f) {
            ps.pushPose();
            ps.translate(0, 0, -1.6f);
            Matrix4f tm = ps.last().pose();
            int textA = argb(a, 0x000000) & 0xFF000000;
            String name = p.getName().getString();
            if (font.width(name) > 52) name = font.plainSubstrByWidth(name, 48) + "..";
            font.drawInBatch(name, bx0, -13, textA | 0x1E2A3C, false, tm, buf, Font.DisplayMode.NORMAL, 0, FULL);
            String hp = String.format("%.0f/%.0f", p.getHealth(), p.getMaxHealth());
            int hpCol = ratio > 0.5f ? 0x2E8B3E : ratio > 0.25f ? 0xC07800 : 0xC0202A;
            font.drawInBatch(hp, bx1 - font.width(hp), -13, textA | hpCol, false, tm, buf, Font.DisplayMode.NORMAL, 0, FULL);
            String lv = String.valueOf(Math.min(s.level, 999));
            ps.pushPose();
            float lvScale = lv.length() > 2 ? 0.55f : 0.75f;
            ps.translate(-36, 11, -0.2f);
            ps.scale(lvScale, lvScale, 1f);
            font.drawInBatch(lv, -font.width(lv) / 2f, -4f, textA | 0xFFFFFF, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, FULL);
            ps.popPose();
            ps.popPose();
        }
    }

    // ---------- helpers ----------
    private static int argb(float alpha, int rgb) {
        return (Mth.clamp((int) (alpha * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    /** เขียว → เหลือง → ส้ม → แดง */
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
        return lerpColor(0x101828, c, f);
    }

    /** สี่เหลี่ยมสีทึบ (ทั้งสองหน้า) — z ติดลบ = ใกล้กล้องกว่า */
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

    private static void circle(VertexConsumer vc, Matrix4f m, float cx, float cy, float r, float z, int argb) {
        int segs = 16;
        int a = (argb >>> 24) & 255, rr = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2 / segs), a1 = (float) ((i + 1) * Math.PI * 2 / segs);
            float x0 = cx + Mth.cos(a0) * r, y0 = cy + Mth.sin(a0) * r, x1 = cx + Mth.cos(a1) * r, y1 = cy + Mth.sin(a1) * r;
            for (int side = 0; side < 2; side++) {
                vc.vertex(m, cx, cy, z).color(rr, g, b, a).uv2(FULL).endVertex();
                if (side == 0) {
                    vc.vertex(m, x0, y0, z).color(rr, g, b, a).uv2(FULL).endVertex();
                    vc.vertex(m, x1, y1, z).color(rr, g, b, a).uv2(FULL).endVertex();
                } else {
                    vc.vertex(m, x1, y1, z).color(rr, g, b, a).uv2(FULL).endVertex();
                    vc.vertex(m, x0, y0, z).color(rr, g, b, a).uv2(FULL).endVertex();
                }
                vc.vertex(m, cx, cy, z).color(rr, g, b, a).uv2(FULL).endVertex();
            }
        }
    }

    private static void texRect(VertexConsumer vc, PoseStack ps, float x0, float y0, float x1, float y1, float z,
                                float u0, float v0, float u1, float v1, int argb) {
        Matrix4f m = ps.last().pose();
        var n = ps.last().normal();
        int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        // หน้าตรง (มองจากกล้อง) ตามด้วยด้านหลัง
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
