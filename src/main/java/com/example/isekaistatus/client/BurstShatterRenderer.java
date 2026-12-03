package com.example.isekaistatus.client;

import com.example.isekaistatus.core.BurstShatterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Random;

/**
 * Counter Burst: เสาแสงพุ่งขึ้น → ผลึกขาวแทงออกจากพื้นเป็นวงรอบตัว
 * → คลื่นแสงบนพื้นขยายออก → เศษผลึกปลิวกระเด็น → ผลึกหดหาย
 */
public class BurstShatterRenderer extends EntityRenderer<BurstShatterEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation("isekaistatus", "textures/misc/white.png");
    private static final int FULL = LightTexture.FULL_BRIGHT;

    public BurstShatterRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public ResourceLocation getTextureLocation(BurstShatterEntity e) { return WHITE; }

    @Override
    public boolean shouldRender(BurstShatterEntity e, Frustum f, double x, double y, double z) { return true; }

    @Override
    public void render(BurstShatterEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float age = e.tickCount + pt;
        float R = Math.max(2f, e.radius());
        float k = R / 5f;
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        Random rnd = new Random(e.getId() * 7919L);

        // 1) เสาแสง
        float beamA = age < 3 ? age / 3f : Math.max(0f, 1f - (age - 3f) / 14f);
        if (beamA > 0f) {
            float w = 0.35f * k * (0.6f + 0.4f * beamA);
            float h = 10f * k;
            HexCoreModel.box(vc, ps, -w, 0f, -w, w, h, w, HexCoreModel.argb(0.85f * beamA, 0xFFFFFF), FULL);
            float w2 = w * 2.6f;
            HexCoreModel.box(vc, ps, -w2, 0f, -w2, w2, h * 0.8f, w2, HexCoreModel.argb(0.22f * beamA, 0xCFEFFF), FULL);
        }

        // 2) แสงวาบตรงกลาง
        if (age < 10) {
            ps.pushPose();
            ps.translate(0, 0.6, 0);
            HexCoreModel.flash(ps, buf, (0.6f + age * 0.35f) * k, 1f - age / 10f);
            ps.popPose();
        }

        // 3) ผลึกแทงออกจากพื้นรอบตัว
        float grow = Mth.clamp(age / 4f, 0f, 1f);
        grow = 1f - (1f - grow) * (1f - grow);
        float fade = 1f - Mth.clamp((age - 18f) / 14f, 0f, 1f);
        int spikes = 34;
        for (int i = 0; i < spikes; i++) {
            float ang = i * 360f / spikes + rnd.nextFloat() * 8f;
            float dist = (0.4f + rnd.nextFloat() * 0.55f) * R * 0.7f;
            float len = (0.9f + rnd.nextFloat() * 1.6f) * k * (1.2f - dist / (R * 0.9f));
            float tilt = 35f + rnd.nextFloat() * 35f;
            float r = (0.10f + rnd.nextFloat() * 0.12f) * k;
            float delay = dist / (R * 0.7f) * 2.5f;
            float gI = Mth.clamp((age - delay) / 3.5f, 0f, 1f);
            gI = 1f - (1f - gI) * (1f - gI);
            if (gI <= 0f || fade <= 0f) continue;
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(ang));
            ps.translate(0, 0, dist * grow);
            ps.mulPose(Axis.XP.rotationDegrees(tilt));
            ps.mulPose(Axis.YP.rotationDegrees(rnd.nextFloat() * 360f));
            float l = len * gI * (0.4f + 0.6f * fade);
            HexCoreModel.bipyramid(vc, ps, 4, r * fade, -0.15f * k, 0.12f * l, l,
                    HexCoreModel.argb(0.95f * fade, 0xFFFFFF), HexCoreModel.argb(0.75f * fade, 0xBFE6FF));
            HexCoreModel.bipyramid(vc, ps, 4, r * 1.9f * fade, -0.2f * k, 0.15f * l, l * 1.1f,
                    HexCoreModel.argb(0.18f * fade, 0xE8F7FF), HexCoreModel.argb(0.12f * fade, 0x9FD8FF));
            ps.popPose();
        }

        // 4) คลื่นแสงบนพื้น
        float ringT = Mth.clamp(age / 12f, 0f, 1f);
        float ringR = (1f - (1f - ringT) * (1f - ringT)) * R * 1.1f;
        float ringA = 1f - ringT;
        if (ringA > 0f) {
            int seg = 64;
            for (int i = 0; i < seg; i++) {
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(i * 360f / seg));
                float half = (float) (Math.PI * ringR / seg) + 0.05f;
                HexCoreModel.box(vc, ps, -half, 0.05f, ringR - 0.25f * k, half, 0.12f, ringR + 0.25f * k,
                        HexCoreModel.argb(0.8f * ringA, 0xEAF8FF), FULL);
                HexCoreModel.box(vc, ps, -half, 0.04f, ringR - 0.9f * k, half, 0.06f, ringR - 0.25f * k,
                        HexCoreModel.argb(0.25f * ringA, 0xBFE6FF), FULL);
                ps.popPose();
            }
        }

        // 5) เศษผลึกปลิว
        for (int i = 0; i < 26; i++) {
            float ang = rnd.nextFloat() * 360f;
            float sp = (0.25f + rnd.nextFloat() * 0.35f) * k;
            float up = 0.25f + rnd.nextFloat() * 0.35f;
            float t = age;
            float x = sp * t, y = 0.5f + up * t - 0.018f * t * t;
            float a = 1f - Mth.clamp(age / 26f, 0f, 1f);
            if (a <= 0f || y < 0f) continue;
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(ang));
            ps.translate(0, y, x);
            ps.mulPose(Axis.XP.rotationDegrees(age * (8 + i)));
            ps.mulPose(Axis.ZP.rotationDegrees(age * (5 + i % 7)));
            float s = (0.6f + rnd.nextFloat() * 0.8f) * k;
            ps.scale(s, s, s);
            HexCoreModel.shard(ps, buf, a);
            ps.popPose();
        }
    }
}
