package com.example.isekaistatus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** วาด Arena Core ในมือ / ในช่องเก็บของ / ตอนถูกโยน เป็นโมเดล 3 มิติ */
public class ArenaCoreItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static ArenaCoreItemRenderer instance;

    public static ArenaCoreItemRenderer get() {
        if (instance == null) instance = new ArenaCoreItemRenderer();
        return instance;
    }

    private ArenaCoreItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float t = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0)
                + Minecraft.getInstance().getFrameTime();
        ps.pushPose();
        ps.translate(0.5, 0.3, 0.5);
        float s = ctx == ItemDisplayContext.GUI ? 0.78f : 0.9f;
        ps.scale(s, s, s);
        if (ctx == ItemDisplayContext.GUI) ps.mulPose(Axis.XP.rotationDegrees(-8f));
        float glow = 0.75f + 0.25f * (float) Math.sin(t * 0.15f);
        HexCoreModel.render(ps, buf, light, t * 1.5f, 0f, glow);
        ps.popPose();
    }
}
