package com.example.isekaistatus.hologram;

import com.example.isekaistatus.network.ModMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** เครื่องฉายโฮโลแกรม: มีคนเดินเข้ามาใกล้ → ตัวละครที่ตั้งไว้จะฉายขึ้นมา (OP คลิกขวาเพื่อตั้งค่า) */
public class HologramBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 4, 15);

    public HologramBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HologramBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (!sp.hasPermissions(2)) {
            if (level.getBlockEntity(pos) instanceof HologramBlockEntity be) HoloAssets.poke(sp, be);
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof HologramBlockEntity be) {
            HologramOpenS2CPacket pkt = new HologramOpenS2CPacket(pos, be.targetName, be.radius, be.scale, be.yaw, be.height, be.mode, be.showName);
            pkt.hasSkin = !be.skinKey.isEmpty(); pkt.hasFig = !be.figKey.isEmpty(); pkt.slim = be.slim;
            ModMessages.sendToPlayer(pkt, sp);
        }
        return InteractionResult.CONSUME;
    }
}
