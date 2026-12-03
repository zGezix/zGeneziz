package com.example.isekaistatus.core;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Arena Core — อุปกรณ์หกเหลี่ยมไซไฟ
 * คลิกขวา: โยนออกไป → ตกพื้นแล้วกางออก สายฟ้าฟาด โดมพลังงานขึ้นคลุม แล้วสร้างสนามประลอง
 * ย่อ + คลิกขวา: เปลี่ยนขนาดสนาม
 */
public class ArenaCoreItem extends Item {
    public static final int[] RADII = {10, 15, 20, 30, 40};

    public ArenaCoreItem(Properties props) {
        super(props);
    }

    public static int radius(ItemStack stack) {
        int r = stack.getOrCreateTag().getInt("ArenaRadius");
        return r <= 0 ? 15 : r;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.pass(stack);
        if (!sp.hasPermissions(2)) {
            sp.displayClientMessage(Component.literal("เฉพาะ OP เท่านั้นที่ใช้ Arena Core ได้").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (player.isShiftKeyDown()) {
            int cur = radius(stack), next = RADII[0];
            for (int i = 0; i < RADII.length; i++) if (RADII[i] == cur) next = RADII[(i + 1) % RADII.length];
            stack.getOrCreateTag().putInt("ArenaRadius", next);
            sp.displayClientMessage(Component.literal("§b⬡ ขนาดสนาม: §f" + next + " §7บล็อก (รัศมี)"), true);
            level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 1.6f);
            return InteractionResultHolder.success(stack);
        }
        ThrownArenaCore thrown = new ThrownArenaCore(level, player);
        thrown.setItem(stack.copyWithCount(1));
        thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.1f, 0.5f);
        level.addFreshEntity(thrown);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1f, 0.8f);
        player.getCooldowns().addCooldown(this, 60);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("รัศมีสนาม: " + radius(stack) + " บล็อก").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("คลิกขวา: โยนเพื่อสร้างสนามประลอง").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("ย่อ + คลิกขวา: เปลี่ยนขนาด").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("OP ตี Core กลางสนาม: ปิดสนาม").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.example.isekaistatus.client.ArenaCoreItemRenderer.get();
            }
        });
    }
}
