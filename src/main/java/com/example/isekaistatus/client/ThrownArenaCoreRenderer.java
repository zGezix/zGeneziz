package com.example.isekaistatus.client;

import com.example.isekaistatus.core.ThrownArenaCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Arena Core ตอนลอยอยู่กลางอากาศ: หมุนเร็ว เอียง วงนอกกาง ไฟสว่างจ้า */
public class ThrownArenaCoreRenderer extends EntityRenderer<ThrownArenaCore> {
    public ThrownArenaCoreRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.3f;
    }

    @Override
    public void render(ThrownArenaCore e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float t = e.tickCount + pt;
        ps.pushPose();
        ps.translate(0, 0.1, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 28f));
        ps.mulPose(Axis.XP.rotationDegrees(25f));
        ps.scale(0.85f, 0.85f, 0.85f);
        ps.translate(0, -0.25, 0);
        HexCoreModel.render(ps, buf, light, t, 6f, 0.6f, 1.2f);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownArenaCore e) {
        return new ResourceLocation("minecraft", "textures/block/iron_block.png");
    }
}
