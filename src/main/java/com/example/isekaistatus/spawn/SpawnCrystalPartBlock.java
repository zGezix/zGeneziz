package com.example.isekaistatus.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * บล็อกล่องหนที่วางซ้อนด้านบนคริสตัล เพื่อให้ hitbox สูงเท่าตัวคริสตัล
 * PART = ระยะห่างลงไปหาฐาน (1 = อยู่เหนือฐานพอดี)
 */
public class SpawnCrystalPartBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 1, 5);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public SpawnCrystalPartBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(PART, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    public static BlockPos basePos(BlockPos pos, BlockState state) {
        return pos.below(state.getValue(PART));
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos base = basePos(pos, state);
        BlockState baseState = level.getBlockState(base);
        if (baseState.getBlock() instanceof SpawnCrystalBlock crystal) {
            return crystal.use(baseState, level, base, player, hand, hit.withPosition(base));
        }
        return InteractionResult.PASS;
    }

    /** ทุบส่วนบน (โหมด creative) = ทุบทั้งคริสตัล */
    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        super.onRemove(state, level, pos, newState, moving);
        if (level.isClientSide || state.is(newState.getBlock())) return;
        BlockPos base = basePos(pos, state);
        if (level.getBlockState(base).getBlock() instanceof SpawnCrystalBlock) {
            level.destroyBlock(base, false);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        BlockState base = level.getBlockState(basePos(pos, state));
        return base.getBlock() instanceof SpawnCrystalBlock ? new ItemStack(base.getBlock()) : ItemStack.EMPTY;
    }
}
