package com.example.isekaistatus.client;

import com.example.isekaistatus.core.BurstShatterEntity;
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
 * Counter Burst — คลื่นกระแทก:
 * แสงวาบ + รัศมีแสงพุ่งออก → คลื่นวงแหวนบนพื้น 3 ระลอก + กำแพงคลื่น → โดมแรงอัดขยายออก
 * → สายฟ้าพลังงานแตกออกรอบตัว (ใช้ render แบบ additive ให้เรืองแสง)
 */
public class BurstShatterRenderer extends EntityRenderer<BurstShatterEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation("isekaistatus", "textures/misc/white.png");
    private static final int SEG = 72;

    public BurstShatterRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public ResourceLocation getTextureLocation(BurstShatterEntity e) { return WHITE; }

    @Override
    public boolean shouldRender(BurstShatterEntity e, Frustum f, double x, double y, double z) { return true; }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    @Override
    public void render(BurstShatterEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float age = e.tickCount + pt;
        float R = Math.max(2f, e.radius());
        float k = R / 5f;
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = ps.last().pose();

        // 1) แสงวาบตรงกลาง + รัศมีแสงพุ่ง
        if (age < 9) {
            float a = 1f - age / 9f;
            Random rr = new Random(e.getId() * 131L);
            int rays = 22;
            for (int i = 0; i < rays; i++) {
                float th = rr.nextFloat() * Mth.TWO_PI;
                float el = (rr.nextFloat() * 0.9f - 0.15f) * Mth.HALF_PI;
                float len = (1.5f + rr.nextFloat() * 2.5f) * k * (0.4f + 0.6f * easeOut(age / 4f));
                Vector3f dir = new Vector3f(Mth.cos(th) * Mth.cos(el), Mth.sin(el), Mth.sin(th) * Mth.cos(el));
                Vector3f a0 = new Vector3f(0, 1f, 0), b0 = new Vector3f(dir).mul(len).add(0, 1f, 0);
                ray(vc, m, a0, b0, 0.22f * k * a, argb(0.9f * a, 0xFFFFFF), argb(0f, 0x9FE4FF));
            }
            for (int s = 0; s < 3; s++) {
                float rs = (0.4f + s * 0.35f) * k * (0.6f + age * 0.15f);
                disc(vc, m, 0, 1f, 0, rs, argb(0.35f * a / (s + 1), 0xE8F8FF));
            }
        }

        // 2) เสาแสงสั้นๆ
        if (age < 10) {
            float a = age < 2 ? age / 2f : 1f - (age - 2f) / 8f;
            float w = 0.45f * k * a;
            box(vc, m, -w, 0, -w, w, 9f * k, w, argb(0.6f * a, 0xEAF8FF));
            float w2 = w * 2.4f;
            box(vc, m, -w2, 0, -w2, w2, 6f * k, w2, argb(0.16f * a, 0x6FCBFF));
        }

        // 3) คลื่นวงแหวนบนพื้น 3 ระลอก + กำแพงคลื่น
        for (int wave = 0; wave < 3; wave++) {
            float t = (age - wave * 3.5f) / 15f;
            if (t <= 0f || t >= 1f) continue;
            float rad = easeOut(t) * R * (1.15f - wave * 0.12f);
            float a = (1f - t) * (wave == 0 ? 1f : 0.6f);
            float band = (0.55f - 0.35f * t) * k;
            ring(vc, m, rad - band, rad, 0.06f, argb(0.9f * a, 0xF4FCFF), argb(0.9f * a, 0xF4FCFF));
            ring(vc, m, rad - band * 3.5f, rad - band, 0.05f, argb(0f, 0x4FC3F7), argb(0.45f * a, 0x7FD6FF));
            ring(vc, m, rad, rad + band * 1.2f, 0.05f, argb(0.5f * a, 0xBFEAFF), argb(0f, 0x4FC3F7));
            if (wave == 0) {
                float wh = (1.8f * (1f - t) + 0.2f) * k;
                wall(vc, m, rad, wh, argb(0.55f * a, 0xDDF5FF), argb(0f, 0x4FC3F7));
            }
        }

        // 4) โดมแรงอัด
        float dt = age / 9f;
        if (dt < 1f) {
            float dr = easeOut(dt) * R * 0.85f;
            float a = 1f - dt;
            int lat = 8;
            for (int i = 0; i < lat; i++) {
                float a0 = i * Mth.HALF_PI / lat, a1 = (i + 1) * Mth.HALF_PI / lat;
                for (int j = 0; j < SEG / 2; j++) {
                    float b0 = j * Mth.TWO_PI / (SEG / 2f), b1 = (j + 1) * Mth.TWO_PI / (SEG / 2f);
                    int col = argb(0.13f * a * (1f - i / (float) lat * 0.5f), 0xBFEAFF);
                    quad(vc, m, sph(dr, a0, b0), sph(dr, a0, b1), sph(dr, a1, b1), sph(dr, a1, b0), col, col);
                }
            }
            for (int j = 0; j < SEG / 2; j++) {
                float b0 = j * Mth.TWO_PI / (SEG / 2f), b1 = (j + 1) * Mth.TWO_PI / (SEG / 2f);
                ray(vc, m, sph(dr, 0.35f, b0), sph(dr, 0.35f, b1), 0.08f * k, argb(0.5f * a, 0xEAF8FF), argb(0.5f * a, 0xEAF8FF));
            }
        }

        // 5) สายฟ้าพลังงานแตกออกรอบตัว
        if (age < 22) {
            float a = age < 14 ? 1f : 1f - (age - 14f) / 8f;
            float reach = easeOut(age / 10f) * R * 1.05f;
            Random rnd = new Random(e.getId() * 977L + (long) (age / 2f));
            int bolts = 12;
            for (int n = 0; n < bolts; n++) {
                float th = n * Mth.TWO_PI / bolts + (rnd.nextFloat() - 0.5f) * 0.4f;
                boolean up = n % 3 == 0;
                Vector3f prev = new Vector3f(Mth.cos(th) * 0.4f, 0.4f + rnd.nextFloat() * 0.6f, Mth.sin(th) * 0.4f);
                int steps = 7;
                for (int s = 1; s <= steps; s++) {
                    float f = s / (float) steps;
                    float d = reach * f;
                    float jit = 0.45f * k * (rnd.nextFloat() - 0.5f) * 2f;
                    float px = Mth.cos(th) * d - Mth.sin(th) * jit, pz = Mth.sin(th) * d + Mth.cos(th) * jit;
                    float py = up ? 0.5f + f * 2.4f * k + (rnd.nextFloat() - 0.5f) * 0.5f : 0.25f + (rnd.nextFloat()) * 0.9f * (1f - f);
                    Vector3f cur = new Vector3f(px, py, pz);
                    float w = (0.12f - 0.08f * f) * k;
                    ray(vc, m, prev, cur, w, argb(a, 0xFFFFFF), argb(a, 0xFFFFFF));
                    ray(vc, m, prev, cur, w * 4f, argb(0.35f * a, 0x6FCBFF), argb(0.35f * a, 0x6FCBFF));
                    if (s == 3 && rnd.nextFloat() < 0.6f) {
                        Vector3f br = new Vector3f(cur).add((rnd.nextFloat() - 0.5f) * 1.2f * k, rnd.nextFloat() * 0.8f, (rnd.nextFloat() - 0.5f) * 1.2f * k);
                        ray(vc, m, cur, br, w * 0.7f, argb(0.8f * a, 0xEAF8FF), argb(0.8f * a, 0xEAF8FF));
                    }
                    prev = cur;
                }
            }
        }
    }

    // ---------- รูปทรง ----------
    private static Vector3f sph(float r, float lat, float lon) {
        return new Vector3f(Mth.cos(lon) * Mth.cos(lat) * r, Mth.sin(lat) * r * 0.65f, Mth.sin(lon) * Mth.cos(lat) * r);
    }

    private static int argb(float a, int rgb) {
        return ((int) (Mth.clamp(a, 0f, 1f) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    /** แผ่นวงแหวนแบนบนพื้น: สีด้านใน → สีด้านนอก */
    private static void ring(VertexConsumer vc, Matrix4f m, float r0, float r1, float y, int cIn, int cOut) {
        if (r1 <= 0) return;
        r0 = Math.max(0, r0);
        for (int j = 0; j < SEG; j++) {
            float b0 = j * Mth.TWO_PI / SEG, b1 = (j + 1) * Mth.TWO_PI / SEG;
            Vector3f i0 = new Vector3f(Mth.cos(b0) * r0, y, Mth.sin(b0) * r0), i1 = new Vector3f(Mth.cos(b1) * r0, y, Mth.sin(b1) * r0);
            Vector3f o0 = new Vector3f(Mth.cos(b0) * r1, y, Mth.sin(b0) * r1), o1 = new Vector3f(Mth.cos(b1) * r1, y, Mth.sin(b1) * r1);
            quad(vc, m, i0, i1, o1, o0, cIn, cOut);
        }
    }

    /** กำแพงคลื่นทรงกระบอก: ล่างสว่าง → บนจาง */
    private static void wall(VertexConsumer vc, Matrix4f m, float r, float h, int cBot, int cTop) {
        for (int j = 0; j < SEG; j++) {
            float b0 = j * Mth.TWO_PI / SEG, b1 = (j + 1) * Mth.TWO_PI / SEG;
            Vector3f p0 = new Vector3f(Mth.cos(b0) * r, 0, Mth.sin(b0) * r), p1 = new Vector3f(Mth.cos(b1) * r, 0, Mth.sin(b1) * r);
            quad(vc, m, p0, p1, new Vector3f(p1).add(0, h, 0), new Vector3f(p0).add(0, h, 0), cBot, cTop);
        }
    }

    private static void disc(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, int col) {
        // ดิสก์หันทุกทิศ (3 ระนาบ) ให้ดูเป็นลูกแสง
        for (int plane = 0; plane < 3; plane++) {
            for (int j = 0; j < 24; j++) {
                float b0 = j * Mth.TWO_PI / 24, b1 = (j + 1) * Mth.TWO_PI / 24;
                Vector3f c = new Vector3f(x, y, z);
                Vector3f p0 = pl(plane, Mth.cos(b0) * r, Mth.sin(b0) * r).add(c), p1 = pl(plane, Mth.cos(b1) * r, Mth.sin(b1) * r).add(c);
                quad(vc, m, c, c, p1, p0, col, argb(0f, 0xFFFFFF));
            }
        }
    }

    private static Vector3f pl(int plane, float u, float v) {
        return plane == 0 ? new Vector3f(u, v, 0) : plane == 1 ? new Vector3f(u, 0, v) : new Vector3f(0, u, v);
    }

    private static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int col) {
        int top = argb(0f, col & 0xFFFFFF);
        quad(vc, m, new Vector3f(x0, y0, z1), new Vector3f(x1, y0, z1), new Vector3f(x1, y1, z1), new Vector3f(x0, y1, z1), col, top);
        quad(vc, m, new Vector3f(x1, y0, z0), new Vector3f(x0, y0, z0), new Vector3f(x0, y1, z0), new Vector3f(x1, y1, z0), col, top);
        quad(vc, m, new Vector3f(x1, y0, z1), new Vector3f(x1, y0, z0), new Vector3f(x1, y1, z0), new Vector3f(x1, y1, z1), col, top);
        quad(vc, m, new Vector3f(x0, y0, z0), new Vector3f(x0, y0, z1), new Vector3f(x0, y1, z1), new Vector3f(x0, y1, z0), col, top);
    }

    /** แท่งแสงจาก a → b (สองระนาบไขว้กัน) */
    private static void ray(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, float w, int cA, int cB) {
        Vector3f dir = new Vector3f(b).sub(a);
        if (dir.lengthSquared() < 1e-6f) return;
        dir.normalize();
        Vector3f ref = Math.abs(dir.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        Vector3f s1 = new Vector3f(dir).cross(ref).normalize().mul(w / 2);
        Vector3f s2 = new Vector3f(dir).cross(s1).normalize().mul(w / 2);
        quad(vc, m, new Vector3f(a).sub(s1), new Vector3f(a).add(s1), new Vector3f(b).add(s1), new Vector3f(b).sub(s1), cA, cB);
        quad(vc, m, new Vector3f(a).sub(s2), new Vector3f(a).add(s2), new Vector3f(b).add(s2), new Vector3f(b).sub(s2), cA, cB);
    }

    /** quad สองหน้า: จุด a,b ใช้สี c0 / จุด c,d ใช้สี c1 */
    private static void quad(VertexConsumer vc, Matrix4f m, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int c0, int c1) {
        int a0 = c0 >>> 24, r0 = (c0 >> 16) & 255, g0 = (c0 >> 8) & 255, b0 = c0 & 255;
        int a1 = c1 >>> 24, r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
        vc.vertex(m, a.x, a.y, a.z).color(r0, g0, b0, a0).endVertex();
        vc.vertex(m, b.x, b.y, b.z).color(r0, g0, b0, a0).endVertex();
        vc.vertex(m, c.x, c.y, c.z).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, d.x, d.y, d.z).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, d.x, d.y, d.z).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, c.x, c.y, c.z).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, b.x, b.y, b.z).color(r0, g0, b0, a0).endVertex();
        vc.vertex(m, a.x, a.y, a.z).color(r0, g0, b0, a0).endVertex();
    }
}
