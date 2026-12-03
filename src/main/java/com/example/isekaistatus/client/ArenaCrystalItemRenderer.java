package com.example.isekaistatus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** คริสตัลสนาม: ผลึกฟ้าลอยหมุน มีวงแหวนแสง 2 วงโคจรรอบ */
public class ArenaCrystalItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static ArenaCrystalItemRenderer instance;

    public static ArenaCrystalItemRenderer get() {
        if (instance == null) instance = new ArenaCrystalItemRenderer();
        return instance;
    }

    private ArenaCrystalItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float t = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + Minecraft.getInstance().getFrameTime();
        ps.pushPose();
        ps.translate(0.5, 0.5 + 0.04 * Math.sin(t * 0.1), 0.5);
        float s = ctx == ItemDisplayContext.GUI ? 1.0f : 0.9f;
        ps.scale(s, s, s);
        HexCoreModel.crystal(ps, buf, t, 0.85f + 0.15f * (float) Math.sin(t * 0.2f));
        ps.popPose();
    }
}
