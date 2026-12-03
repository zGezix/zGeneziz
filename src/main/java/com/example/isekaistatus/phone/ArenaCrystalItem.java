package com.example.isekaistatus.phone;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * คริสตัลสนาม (แทนโทรศัพท์): คลิกขวาที่อากาศ = เปิดหน้าจัดการสนาม
 * OP คลิกขวาที่บล็อก = เลือกมุมสนามประลอง (มุม 1 → มุม 2 สลับกัน)
 */
public class ArenaCrystalItem extends Item {
    public ArenaCrystalItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            PhoneServer.sendData(sp, true);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            // ย่อ + คลิกขวาบล็อก = เปิดโทรศัพท์เหมือนเดิม
            if (!ctx.getLevel().isClientSide && player instanceof ServerPlayer sp) PhoneServer.sendData(sp, true);
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
        if (!ctx.getLevel().isClientSide && player instanceof ServerPlayer sp) {
            if (sp.hasPermissions(2)) PhoneServer.setCorner(sp, ctx.getClickedPos());
            else PhoneServer.sendData(sp, true);
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.example.isekaistatus.client.ArenaCrystalItemRenderer.get();
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("คลิกขวา: เปิดหน้าจัดการสนาม").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("OP คลิกขวาที่บล็อก: เลือกมุมสนามประลอง").withStyle(ChatFormatting.DARK_GRAY));
    }
}
