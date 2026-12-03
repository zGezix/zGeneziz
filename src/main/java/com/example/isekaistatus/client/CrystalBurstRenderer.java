package com.example.isekaistatus.client;

import com.example.isekaistatus.core.ArenaCoreEntity;
import com.example.isekaistatus.core.CrystalBurstEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Random;

/** คริสตัลสนามลอยขึ้น → แตก → เศษผลึกล้อมเป็นวงแล้วหดหาย */
public class CrystalBurstRenderer extends EntityRenderer<CrystalBurstEntity> {
    private static final int SHARDS = 16;

    public CrystalBurstRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(CrystalBurstEntity e) {
        return new ResourceLocation("isekaistatus", "textures/misc/white.png");
    }

    @Override
    public boolean shouldRender(CrystalBurstEntity e, Frustum f, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(CrystalBurstEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float age = e.tickCount + pt;
        float top = 2.6f;
        int FULL = LightTexture.FULL_BRIGHT;
        if (age < CrystalBurstEntity.SHATTER) {
            float rise = ArenaCoreEntity.easeOut(age / CrystalBurstEntity.SHATTER);
            float shake = age > CrystalBurstEntity.SHATTER - 8 ? (float) Math.sin(age * 3.3f) * 0.04f : 0f;
            ps.pushPose();
            ps.translate(shake, rise * top, -shake);
            float s = 1.2f + rise * 0.6f;
            ps.scale(s, s, s);
            HexCoreModel.crystal(ps, buf, age * (1f + rise * 6f), 0.9f + rise * 0.6f);
            ps.popPose();
            return;
        }
        float k = age - CrystalBurstEntity.SHATTER;
        if (k < 8) {
            ps.pushPose();
            ps.translate(0, top, 0);
            HexCoreModel.flash(ps, buf, 0.3f + k * 0.22f, 1f - k / 8f);
            ps.popPose();
        }
        float spread = ArenaCoreEntity.easeOut(k / 14f);
        float shrink = 1f - Mth.clamp((k - 22f) / 20f, 0f, 1f);
        if (shrink <= 0f) return;
        Random r = new Random(e.getId() * 4099L);
        for (int i = 0; i < SHARDS; i++) {
            float base = i * 360f / SHARDS + r.nextFloat() * 10f;
            float dist = (1.3f + r.nextFloat() * 0.9f) * spread;
            float yOff = (r.nextFloat() - 0.5f) * 0.9f * spread;
            float spinA = r.nextFloat() * 360f, spinV = 5f + r.nextFloat() * 9f;
            ps.pushPose();
            ps.translate(0, top + yOff, 0);
            ps.mulPose(Axis.YP.rotationDegrees(base + k * 2.2f));
            ps.translate(0, 0, dist);
            ps.mulPose(Axis.XP.rotationDegrees(spinA + k * spinV));
            ps.mulPose(Axis.ZP.rotationDegrees(spinA * 0.7f + k * spinV * 0.5f));
            float sc = 1.6f * shrink;
            ps.scale(sc, sc, sc);
            HexCoreModel.shard(ps, buf, shrink);
            ps.popPose();
        }
    }
}
