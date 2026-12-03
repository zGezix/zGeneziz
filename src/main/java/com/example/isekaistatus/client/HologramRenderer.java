package com.example.isekaistatus.client;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.hologram.HologramBlockEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * เครื่องฉายโฮโลแกรม: คนเดินเข้ามาในรัศมี → ลำแสงพุ่งขึ้น แล้วตัวละครค่อยๆ ก่อตัวจากล่างขึ้นบน
 * มีวงแสนสแกนเลื่อนขึ้นลง กระพริบเหมือนสัญญาณภาพ และชื่อลอยด้านบน
 */
public class HologramRenderer implements BlockEntityRenderer<HologramBlockEntity> {
    private static boolean warned;

    public HologramRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public boolean shouldRenderOffScreen(HologramBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public void render(HologramBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        long nowMs = System.currentTimeMillis();
        float dt = be.lastFrame == 0 ? 0 : Mth.clamp((nowMs - be.lastFrame) / 1000f, 0f, 0.1f);
        be.lastFrame = nowMs;
        Vec3 c = Vec3.atBottomCenterOf(be.getBlockPos());
        boolean want = be.profileTag != null && mc.player.position().distanceTo(c) <= be.radius;
        be.appear = want ? Math.min(1f, be.appear + dt * 1.6f) : Math.max(0f, be.appear - dt * 2.4f);
        float t = (mc.level.getGameTime() % 24000L) + pt;

        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = ps.last().pose();
        // วงแสงที่ฐาน (มีตลอด หายใจช้าๆ)
        float idle = 0.35f + 0.15f * Mth.sin(t * 0.08f) + 0.5f * be.appear;
        ring(vc, m, 0.5f, 0.27f, 0.5f, 0.34f, 0.44f, argb(0.7f * idle, 0x6FD8FF), argb(0f, 0x4FC3F7));
        ring(vc, m, 0.5f, 0.27f, 0.5f, 0.18f, 0.24f, argb(0.9f * idle, 0xEAF8FF), argb(0.2f * idle, 0x4FC3F7));
        if (be.appear <= 0.001f) return;

        float a = be.appear;
        float form = easeOut(a);
        float h = (1.95f * be.scale + 0.3f) * form;
        float base = 0.27f + be.height;
        // ลำแสงทรงกรวย
        cone(vc, m, 0.5f, 0.27f, 0.5f, 0.42f, 0.42f + 0.25f * be.scale, base + h + 0.2f - 0.27f, argb(0.28f * a, 0x7FDBFF), argb(0f, 0x4FC3F7));
        // วงสแกนเลื่อนขึ้นลง
        for (int i = 0; i < 3; i++) {
            float k = ((t * 0.02f + i / 3f) % 1f);
            float y = base + k * h;
            float rr = 0.35f + 0.25f * be.scale;
            ring(vc, m, 0.5f, y, 0.5f, rr - 0.03f, rr, argb(0.55f * a * (1 - k * 0.6f), 0xBFF0FF), argb(0.55f * a * (1 - k * 0.6f), 0xBFF0FF));
        }

        // ตัวละคร
        HologramPlayer hp = player(be, mc);
        if (hp != null) {
            float yaw = switch (be.mode) {
                case HologramBlockEntity.MODE_SPIN -> (t * 2f) % 360f;
                case HologramBlockEntity.MODE_LOOK -> {
                    double dx = mc.player.getX() - c.x, dz = mc.player.getZ() - c.z;
                    yield (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
                }
                default -> be.yaw;
            };
            hp.setPos(c.x, c.y + base, c.z);
            hp.xo = hp.getX(); hp.yo = hp.getY(); hp.zo = hp.getZ();
            hp.setYRot(yaw); hp.yRotO = yaw;
            hp.yBodyRot = yaw; hp.yBodyRotO = yaw;
            hp.yHeadRot = yaw; hp.yHeadRotO = yaw;
            hp.setXRot(0); hp.xRotO = 0;
            hp.tickCount = (int) t;

            boolean glitch = (nowMs / 90) % 37 == 0 || a < 0.98f && (nowMs / 60) % 3 == 0;
            ps.pushPose();
            ps.translate(0.5 + (glitch ? 0.04 : 0), base, 0.5);
            ps.scale(be.scale, be.scale * form, be.scale);
            EntityRenderDispatcher d = mc.getEntityRenderDispatcher();
            boolean shadows = mc.options.entityShadows().get();
            d.setRenderShadow(false);
            try {
                d.render(hp, 0, 0, 0, yaw, pt, ps, buf, LightTexture.FULL_BRIGHT);
            } catch (Throwable ex) {
                if (!warned) { warned = true; IsekaiStatusMod.LOGGER.warn("[Hologram] render failed", ex); }
            } finally {
                d.setRenderShadow(shadows);
            }
            ps.popPose();
        }

        // ชื่อ
        if (be.showName && a > 0.6f) {
            GameProfile gp = be.profile();
            String name = gp != null && gp.getName() != null ? gp.getName() : be.targetName;
            ps.pushPose();
            ps.translate(0.5, base + h + 0.35, 0.5);
            ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            ps.scale(-0.025f, -0.025f, 0.025f);
            Font f = mc.font;
            int alpha = (int) (Mth.clamp((a - 0.6f) / 0.4f, 0, 1) * 255);
            Component txt = Component.literal("✦ " + name + " ✦");
            f.drawInBatch(txt, -f.width(txt) / 2f, 0, (Math.max(alpha, 8) << 24) | 0xB8ECFF, false, ps.last().pose(), buf,
                    Font.DisplayMode.NORMAL, (int) (alpha * 0.4f) << 24, LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
    }

    private static HologramPlayer player(HologramBlockEntity be, Minecraft mc) {
        if (be.clientCache instanceof HologramPlayer hp && hp.level() == mc.level) {
            // โหมดแช่แข็ง: ถ้า Figura ล้าง avatar ไป (เช่นเปลี่ยนโลก) ใส่กลับให้
            if (!be.figKey.isEmpty() && (mc.level.getGameTime() % 40 == 0) && !HoloFigura.isLoaded(hp.getUUID())) applyFig(be, hp);
            return hp;
        }
        GameProfile gp = be.profile();
        if (gp == null || gp.getId() == null) return null;
        try {
            GameProfile use = gp;
            if (be.frozen()) {
                // UUID ปลอม (version 3) → Essential/Figura จะไม่ดึงรูปลักษณ์ล่าสุดของตัวจริงมาทับ
                java.util.UUID fake = java.util.UUID.nameUUIDFromBytes(("isekai_holo:" + be.getBlockPos().asLong() + ":" + be.skinKey + ":" + be.figKey).getBytes());
                use = new GameProfile(fake, gp.getName());
                use.getProperties().putAll(gp.getProperties());
            }
            HologramPlayer hp = new HologramPlayer(mc.level, use, be.skinKey, be.slim);
            if (!be.figKey.isEmpty() && !applyFig(be, hp)) return hp; // รอไฟล์ Figura ยังไม่ cache
            be.clientCache = hp;
            return hp;
        } catch (Throwable ex) {
            if (!warned) { warned = true; IsekaiStatusMod.LOGGER.warn("[Hologram] create failed", ex); }
            return null;
        }
    }

    private static boolean applyFig(HologramBlockEntity be, HologramPlayer hp) {
        net.minecraft.nbt.CompoundTag nbt = HoloAssetCache.figura(be.figKey);
        if (nbt == null) return false;
        HoloFigura.apply(hp.getUUID(), nbt);
        return true;
    }

    private static float easeOut(float x) {
        x = Mth.clamp(x, 0, 1);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private static int argb(float a, int rgb) {
        return ((int) (Mth.clamp(a, 0, 1) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static void ring(VertexConsumer vc, Matrix4f m, float cx, float y, float cz, float r0, float r1, int cIn, int cOut) {
        int seg = 40;
        for (int j = 0; j < seg; j++) {
            float b0 = j * Mth.TWO_PI / seg, b1 = (j + 1) * Mth.TWO_PI / seg;
            quad(vc, m,
                    cx + Mth.cos(b0) * r0, y, cz + Mth.sin(b0) * r0,
                    cx + Mth.cos(b1) * r0, y, cz + Mth.sin(b1) * r0,
                    cx + Mth.cos(b1) * r1, y, cz + Mth.sin(b1) * r1,
                    cx + Mth.cos(b0) * r1, y, cz + Mth.sin(b0) * r1, cIn, cOut);
        }
    }

    private static void cone(VertexConsumer vc, Matrix4f m, float cx, float y, float cz, float rBot, float rTop, float h, int cBot, int cTop) {
        int seg = 32;
        for (int j = 0; j < seg; j++) {
            float b0 = j * Mth.TWO_PI / seg, b1 = (j + 1) * Mth.TWO_PI / seg;
            quad(vc, m,
                    cx + Mth.cos(b0) * rBot, y, cz + Mth.sin(b0) * rBot,
                    cx + Mth.cos(b1) * rBot, y, cz + Mth.sin(b1) * rBot,
                    cx + Mth.cos(b1) * rTop, y + h, cz + Mth.sin(b1) * rTop,
                    cx + Mth.cos(b0) * rTop, y + h, cz + Mth.sin(b0) * rTop, cBot, cTop);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int c0, int c1) {
        int a0 = c0 >>> 24, r0 = (c0 >> 16) & 255, g0 = (c0 >> 8) & 255, b0 = c0 & 255;
        int a1 = c1 >>> 24, r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
        vc.vertex(m, ax, ay, az).color(r0, g0, b0, a0).endVertex();
        vc.vertex(m, bx, by, bz).color(r0, g0, b0, a0).endVertex();
        vc.vertex(m, cx, cy, cz).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, dx, dy, dz).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, dx, dy, dz).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, cx, cy, cz).color(r1, g1, b1, a1).endVertex();
        vc.vertex(m, bx, by, bz).color(r0, g0, b0, a0).endVertex();
        vc.vertex(m, ax, ay, az).color(r0, g0, b0, a0).endVertex();
    }
}
