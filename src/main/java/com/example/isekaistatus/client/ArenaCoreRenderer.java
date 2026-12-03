package com.example.isekaistatus.client;

import com.example.isekaistatus.core.ArenaCoreEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/**
 * Core กลางสนาม + โดมพลังงานไซไฟตอนกาง
 * ไทม์ไลน์ (tick): 0-14 ตกพื้น/กางออก · 15-55 โดมไต่ขึ้น · 55-90 ค้าง · 90-120 โดมจาง + Core ลอยขึ้น
 *                 118 ระเบิด · 118-170 เศษล้อมรอบเป็นวงแล้วหดหาย · 172 entity หายไป
 * ระหว่างโดมอยู่มีสายฟ้าวิ่งบนผิวโดม + สายฟ้าจากยอดโดมลงมาที่ Core
 */
public class ArenaCoreRenderer extends EntityRenderer<ArenaCoreEntity> {
    private static final ResourceLocation TEX = new ResourceLocation("minecraft", "textures/block/iron_block.png");
    private static final int LAT = 12, LON = 36;
    public static final float EXPLODE = 118f;
    private static final int FRAGMENTS = 18;

    public ArenaCoreRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.6f;
    }

    @Override
    public ResourceLocation getTextureLocation(ArenaCoreEntity e) {
        return TEX;
    }

    @Override
    public boolean shouldRender(ArenaCoreEntity e, Frustum frustum, double x, double y, double z) {
        return e.distanceToSqr(x, y, z) < 256 * 256;
    }

    @Override
    public void render(ArenaCoreEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float age = (e.level().getGameTime() - e.deployTime()) + pt;
        float t = e.level().getGameTime() + pt;

        // ---- ตัว Core: กาง → ค้าง → ลอยขึ้น → ระเบิด → เศษล้อมรอบแล้วหาย ----
        if (age < EXPLODE) {
            float unfold = ArenaCoreEntity.easeOut((age - 4f) / 12f);
            float riseUp = age > 90 ? ArenaCoreEntity.easeOut((age - 90f) / (EXPLODE - 90f)) : 0f;
            float hover = age < 40 ? 0.35f * (float) Math.sin(Mth.clamp(age / 40f, 0, 1) * Math.PI) : 0f;
            float spin = 1.5f + (age < 60 ? (60 - Math.max(age, 0)) * 0.2f : 0f) + riseUp * 14f;
            float shake = riseUp > 0.6f ? (float) Math.sin(t * 3.1f) * 0.03f * riseUp : 0f;
            ps.pushPose();
            ps.translate(shake, 0.02 + hover + riseUp * 3.5f, -shake);
            ps.scale(1.6f, 1.6f, 1.6f);
            HexCoreModel.render(ps, buf, light, t, spin, unfold, 1f + riseUp * 0.5f);
            ps.popPose();
        } else {
            float k = age - EXPLODE;
            // แสงวาบ
            if (k < 10) {
                ps.pushPose();
                ps.translate(0, 0.02 + 3.5f + 0.5f, 0);
                HexCoreModel.flash(ps, buf, 0.5f + k * 0.35f, 1f - k / 10f);
                ps.popPose();
            }
            // เศษล้อมรอบเป็นวง หมุนช้าๆ แล้วหดหาย
            float spread = ArenaCoreEntity.easeOut(k / 22f);
            float shrink = 1f - Mth.clamp((k - 30f) / 22f, 0f, 1f);
            if (shrink > 0f) {
                java.util.Random fr = new java.util.Random(e.getId() * 7919L);
                for (int i = 0; i < FRAGMENTS; i++) {
                    float base = i * 360f / FRAGMENTS + fr.nextFloat() * 12f;
                    float dist = (2.2f + fr.nextFloat() * 1.8f) * spread;
                    float yOff = (fr.nextFloat() - 0.5f) * 1.2f * spread;
                    float spinA = fr.nextFloat() * 360f, spinV = 6f + fr.nextFloat() * 10f;
                    ps.pushPose();
                    ps.translate(0, 0.02 + 3.5f + 0.5f + yOff - k * 0.01f, 0);
                    ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(base + k * 1.2f));
                    ps.translate(0, 0, dist);
                    ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(spinA + k * spinV));
                    ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(spinA * 0.5f + k * spinV * 0.6f));
                    float sc = 1.4f * shrink;
                    ps.scale(sc, sc, sc);
                    HexCoreModel.fragment(ps, buf, light, shrink);
                    ps.popPose();
                }
            }
        }

        // ---- โดม ----
        if (age < 0 || age > 125) return;
        float r = Math.max(2f, e.radius());
        float h = Math.max(4f, Math.min(e.height(), r));
        float rise = ArenaCoreEntity.easeOut((age - 15f) / 40f);     // 0..1 ความสูงที่โดมไต่ขึ้น
        float alpha = age < 90 ? 1f : 1f - (age - 90f) / 30f;
        if (rise <= 0f || alpha <= 0f) return;

        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = ps.last().pose();
        float maxLat = rise * (float) (Math.PI / 2);  // ไต่จากขอบล่างขึ้นยอด

        // ผิวโดมจางๆ
        for (int i = 0; i < LAT; i++) {
            float a0 = i * (float) (Math.PI / 2) / LAT, a1 = (i + 1) * (float) (Math.PI / 2) / LAT;
            if (a0 >= maxLat) break;
            a1 = Math.min(a1, maxLat);
            for (int j = 0; j < LON; j++) {
                float b0 = j * (float) (Math.PI * 2) / LON, b1 = (j + 1) * (float) (Math.PI * 2) / LON;
                Vector3f p00 = sph(r, h, a0, b0), p01 = sph(r, h, a0, b1), p11 = sph(r, h, a1, b1), p10 = sph(r, h, a1, b0);
                int col = argb(0.10f * alpha, 0x2A7BFF);
                quad2(vc, m, p00, p01, p11, p10, col);
            }
        }
        // เส้นกริดหกเหลี่ยม/ละติจูด-ลองจิจูด
        int grid = argb(0.55f * alpha, 0x63D4FF);
        for (int i = 1; i <= LAT; i++) {
            float a = i * (float) (Math.PI / 2) / LAT;
            if (a > maxLat) break;
            for (int j = 0; j < LON; j++) {
                float b0 = j * (float) (Math.PI * 2) / LON, b1 = (j + 1) * (float) (Math.PI * 2) / LON;
                line(vc, m, sph(r, h, a, b0), sph(r, h, a, b1), 0.05f, grid);
            }
        }
        for (int j = 0; j < LON; j += 2) {
            float b = j * (float) (Math.PI * 2) / LON + ((j / 2) % 2) * (float) (Math.PI / LON);
            int steps = 10;
            for (int k = 0; k < steps; k++) {
                float a0 = k * maxLat / steps, a1 = (k + 1) * maxLat / steps;
                line(vc, m, sph(r, h, a0, b), sph(r, h, a1, b), 0.05f, grid);
            }
        }
        // ขอบนำที่กำลังไต่ขึ้น (สว่าง)
        if (rise < 1f) {
            int edge = argb(0.95f * alpha, 0xE8FBFF);
            for (int j = 0; j < LON * 2; j++) {
                float b0 = j * (float) (Math.PI * 2) / (LON * 2), b1 = (j + 1) * (float) (Math.PI * 2) / (LON * 2);
                line(vc, m, sph(r, h, maxLat, b0), sph(r, h, maxLat, b1), 0.18f, edge);
            }
        }
        // วงแหวนพลังงานที่พื้น
        int ring = argb(0.8f * alpha, 0x4FC3F7);
        for (int j = 0; j < LON * 2; j++) {
            float b0 = j * (float) (Math.PI * 2) / (LON * 2), b1 = (j + 1) * (float) (Math.PI * 2) / (LON * 2);
            line(vc, m, sph(r, h, 0.01f, b0), sph(r, h, 0.01f, b1), 0.25f, ring);
        }

        // ---- สายฟ้า ----
        Random rnd = new Random(e.getId() * 31L + (long) (t / 3f));
        int bolts = age < 60 ? 6 : 3;
        int boltCol = argb(alpha, 0xF2FDFF), boltGlow = argb(0.45f * alpha, 0x5FC8FF);
        for (int n = 0; n < bolts; n++) {
            float a = rnd.nextFloat() * maxLat, b = rnd.nextFloat() * (float) (Math.PI * 2);
            Vector3f prev = sph(r, h, a, b);
            for (int s = 0; s < 9; s++) {
                a = Mth.clamp(a + (rnd.nextFloat() - 0.5f) * 0.25f, 0.02f, maxLat);
                b += (rnd.nextFloat() - 0.3f) * 0.18f;
                Vector3f next = sph(r * 1.01f, h * 1.01f, a, b);
                line(vc, m, prev, next, 0.22f, boltGlow);
                line(vc, m, prev, next, 0.07f, boltCol);
                prev = next;
            }
        }
        // สายฟ้าจากยอดโดมลงมาที่ Core (ตอนโดมขึ้นเต็ม)
        if (rise > 0.95f && age < 90) {
            Vector3f prev = new Vector3f(0, h, 0);
            for (int s = 1; s <= 10; s++) {
                float yy = h * (1f - s / 10f);
                Vector3f next = new Vector3f((rnd.nextFloat() - 0.5f) * 0.8f * (s < 10 ? 1 : 0), Math.max(yy, 0.4f), (rnd.nextFloat() - 0.5f) * 0.8f * (s < 10 ? 1 : 0));
                line(vc, m, prev, next, 0.3f, boltGlow);
                line(vc, m, prev, next, 0.1f, boltCol);
                prev = next;
            }
        }
    }

    /** จุดบนครึ่งทรงกลมรี: lat 0 = ขอบพื้น, π/2 = ยอด */
    private static Vector3f sph(float r, float h, float lat, float lon) {
        float c = Mth.cos(lat);
        return new Vector3f(Mth.cos(lon) * r * c, Mth.sin(lat) * h, Mth.sin(lon) * r * c);
    }

    private static int argb(float a, int rgb) {
        return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    /** เส้นหนาเป็นริบบิ้น 2 แผ่นไขว้กัน (มองเห็นได้ทุกมุม) */
    private static void line(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, float w, int argb) {
        Vector3f dir = new Vector3f(b).sub(a);
        if (dir.lengthSquared() < 1e-6f) return;
        Vector3f mid = new Vector3f(a).add(b).mul(0.5f);
        Vector3f nrm = new Vector3f(mid).normalize();                 // ตั้งฉากกับผิวโดม
        Vector3f side = new Vector3f(dir).cross(nrm).normalize().mul(w / 2);
        Vector3f up = new Vector3f(nrm).mul(w / 2);
        quad2(vc, m, new Vector3f(a).sub(side), new Vector3f(b).sub(side), new Vector3f(b).add(side), new Vector3f(a).add(side), argb);
        quad2(vc, m, new Vector3f(a).sub(up), new Vector3f(b).sub(up), new Vector3f(b).add(up), new Vector3f(a).add(up), argb);
    }

    private static void quad2(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb) {
        int al = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, bl = argb & 255;
        vc.vertex(m, a.x, a.y, a.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, b.x, b.y, b.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, c.x, c.y, c.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, d.x, d.y, d.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, d.x, d.y, d.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, c.x, c.y, c.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, b.x, b.y, b.z).color(r, g, bl, al).endVertex();
        vc.vertex(m, a.x, a.y, a.z).color(r, g, bl, al).endVertex();
    }
}
