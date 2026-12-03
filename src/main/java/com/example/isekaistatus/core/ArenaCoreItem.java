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
 * ย่อ + คลิกขวา: หน้าตั้งค่า (รัศมี/ความสูง/ชื่อ อิสระ) + แก้หรือลบสนามที่ยืนอยู่
 */
public class ArenaCoreItem extends Item {

    public ArenaCoreItem(Properties props) {
        super(props);
    }

    public static int radius(ItemStack stack) {
        int r = stack.getOrCreateTag().getInt("ArenaRadius");
        return r <= 0 ? 15 : r;
    }

    public static int height(ItemStack stack) {
        int h = stack.getOrCreateTag().getInt("ArenaHeight");
        return h <= 0 ? 16 : h;
    }

    public static String name(ItemStack stack) {
        return stack.getOrCreateTag().getString("ArenaName");
    }

    public static String preset(ItemStack stack) {
        String p = stack.getOrCreateTag().getString("ArenaPreset");
        return p.isEmpty() ? "none" : p;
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
            // ย่อ + คลิกขวา: เปิดหน้าตั้งค่าสนาม (ตั้งได้อิสระ + แก้/ลบสนามที่ยืนอยู่)
            com.example.isekaistatus.arena.ArenaData.Arena here = com.example.isekaistatus.arena.ArenaData.get(sp.server)
                    .find(sp.level().dimension(), sp.position());
            int hr = 0, hh = 0;
            String hn = "";
            if (here != null) {
                var b = here.box();
                hn = here.name();
                hr = (int) Math.round(Math.max(b.maxX - b.minX, b.maxZ - b.minZ) / 2 - 0.5);
                hh = (int) Math.round(b.maxY - b.minY - 3);
            }
            com.example.isekaistatus.network.ModMessages.sendToPlayer(new com.example.isekaistatus.network.CoreConfigS2CPacket(
                    radius(stack), height(stack), name(stack), hn, hr, hh, preset(stack),
                    com.example.isekaistatus.arena.ArenaStructures.presets().stream().map(pr -> new String[]{pr.id(), pr.display()}).toList()), sp);
            return InteractionResultHolder.success(stack);
        }
        ThrownArenaCore thrown = new ThrownArenaCore(level, player);
        thrown.setItem(stack.copyWithCount(1));
        thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.1f, 0.5f);
        level.addFreshEntity(thrown);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.55f, 0.8f);
        player.getCooldowns().addCooldown(this, 60);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String n = name(stack);
        tooltip.add(Component.literal("สนาม: " + (n.isEmpty() ? "(ตั้งชื่ออัตโนมัติ)" : n)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("รัศมี " + radius(stack) + " · สูง " + height(stack) + " บล็อก").withStyle(ChatFormatting.AQUA));
        if (!preset(stack).equals("none"))
            tooltip.add(Component.literal("สิ่งปลูกสร้าง: " + com.example.isekaistatus.arena.ArenaStructures.display(preset(stack))).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("คลิกขวา: โยนเพื่อสร้างสนามประลอง").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("ย่อ + คลิกขวา: ตั้งค่า / แก้หรือลบสนามที่ยืนอยู่").withStyle(ChatFormatting.GRAY));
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
