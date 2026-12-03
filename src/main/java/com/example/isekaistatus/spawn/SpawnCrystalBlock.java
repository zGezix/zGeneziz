package com.example.isekaistatus.spawn;

import com.example.isekaistatus.network.CrystalInfoS2CPacket;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * คริสตัลจุดเกิด
 * - คลิกขวา: OP เปิดหน้าจอเลือกทีม (สูงสุด 5 ทีม), คนทั่วไปดูได้อย่างเดียว
 * - ขุดไม่ได้ ยกเว้นโหมด creative — ทุบแล้วจุดเกิดจะถูกลบ
 */
public class SpawnCrystalBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    private final CrystalType crystalType;

    public SpawnCrystalBlock(CrystalType type, Properties props) {
        super(props);
        this.crystalType = type;
    }

    public CrystalType getCrystalType() {
        return crystalType;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED; // วาดด้วย CrystalRenderer ทั้งหมด
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpawnCrystalBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide && level.getServer() != null && !oldState.is(state.getBlock())) {
            SpawnCrystalData.get(level.getServer()).getOrCreate(level.dimension(), pos, crystalType);
            // วางส่วนบนล่องหนให้ hitbox สูงเท่าคริสตัล (ข้ามช่องที่มีบล็อกอื่นอยู่)
            for (int i = 1; i < crystalType.height; i++) {
                BlockPos up = pos.above(i);
                if (level.isOutsideBuildHeight(up)) break;
                if (level.getBlockState(up).canBeReplaced()) {
                    level.setBlock(up, ModBlocks.CRYSTAL_PART.get().defaultBlockState().setValue(SpawnCrystalPartBlock.PART, i), Block.UPDATE_ALL);
                }
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && level.getServer() != null && !state.is(newState.getBlock())) {
            SpawnCrystalData.get(level.getServer()).remove(level.dimension(), pos);
            for (int i = 1; i <= 5; i++) {
                BlockPos up = pos.above(i);
                BlockState s = level.getBlockState(up);
                if (s.getBlock() instanceof SpawnCrystalPartBlock && s.getValue(SpawnCrystalPartBlock.PART) == i) {
                    level.setBlock(up, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (sp.hasPermissions(2)) {
                sendInfo(sp, pos, crystalType); // OP: เปิดหน้าจอเลือกทีม
            } else {
                // คนทั่วไป: ไม่เปิดหน้าจอ แค่บอกว่าเป็นจุดเกิดของทีมไหน
                SpawnCrystalData.Entry entry = SpawnCrystalData.get(sp.server).get(level.dimension(), pos);
                String teams = (entry == null || entry.teams.isEmpty()) ? "§7ยังไม่มีทีม" : "§e" + String.join("§7, §e", entry.teams);
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§d✦ จุดเกิด " + crystalType.displayName + " §f— ทีม: " + teams), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void sendInfo(ServerPlayer player, BlockPos pos, CrystalType type) {
        SpawnCrystalData.Entry entry = SpawnCrystalData.get(player.server).getOrCreate(player.level().dimension(), pos, type);
        List<String> all = new ArrayList<>();
        for (PlayerTeam t : player.getScoreboard().getPlayerTeams()) all.add(t.getName());
        all.sort(String::compareToIgnoreCase);
        ModMessages.sendToPlayer(new CrystalInfoS2CPacket(pos, type.id, all, new ArrayList<>(entry.teams), player.hasPermissions(2)), player);
    }

    // ---------- เอฟเฟกต์อนุภาค (ฝั่ง client) ----------
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        double cx = pos.getX() + 0.5, cy = pos.getY(), cz = pos.getZ() + 0.5;
        switch (crystalType) {
            case FANTASY -> {
                for (int i = 0; i < 2; i++) {
                    level.addParticle(ParticleTypes.END_ROD, cx + (r.nextDouble() - 0.5) * 2.5, cy + 0.5 + r.nextDouble() * 3.5,
                            cz + (r.nextDouble() - 0.5) * 2.5, 0, 0.01, 0);
                }
                level.addParticle(new DustParticleOptions(new Vector3f(1.0f, 0.5f, 0.95f), 1.2f),
                        cx + (r.nextDouble() - 0.5) * 2, cy + r.nextDouble() * 4, cz + (r.nextDouble() - 0.5) * 2, 0, 0, 0);
            }
            case DEMON -> {
                for (int i = 0; i < 3; i++) {
                    level.addParticle(new DustParticleOptions(new Vector3f(0.55f, 0.0f, 0.02f), 1.6f),
                            cx + (r.nextDouble() - 0.5) * 3, cy + r.nextDouble() * 4, cz + (r.nextDouble() - 0.5) * 3, 0, 0, 0);
                }
                level.addParticle(ParticleTypes.LARGE_SMOKE, cx + (r.nextDouble() - 0.5) * 1.5, cy + 0.2,
                        cz + (r.nextDouble() - 0.5) * 1.5, 0, 0.03, 0);
                level.addParticle(ParticleTypes.CRIMSON_SPORE, cx + (r.nextDouble() - 0.5) * 4, cy + r.nextDouble() * 4,
                        cz + (r.nextDouble() - 0.5) * 4, 0, 0, 0);
                if (r.nextInt(120) == 0) {
                    level.playLocalSound(cx, cy + 1, cz, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, 0.8f, 0.6f, false);
                }
            }
            case CYBER -> {
                if (r.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, cx + (r.nextDouble() - 0.5) * 1.2, cy + r.nextDouble() * 4.5,
                            cz + (r.nextDouble() - 0.5) * 1.2, (r.nextDouble() - 0.5) * 0.4, 0.05, (r.nextDouble() - 0.5) * 0.4);
                }
                level.addParticle(ParticleTypes.END_ROD, cx, cy + 5.1, cz, 0, 0.04, 0);
                if (r.nextInt(80) == 0) {
                    level.playLocalSound(cx, cy + 1, cz, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5f, 1.6f, false);
                }
            }
            case MONSTER -> {
                // อักขระลอยดูดเข้าหาศิลา แบบโต๊ะ enchant
                for (int i = 0; i < 3; i++) {
                    double ox = (r.nextDouble() - 0.5) * 5, oy = r.nextDouble() * 3, oz = (r.nextDouble() - 0.5) * 5;
                    level.addParticle(ParticleTypes.ENCHANT, cx, cy + 1.5 + oy * 0.3, cz, ox, oy - 1.0, oz);
                }
                if (r.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, cx + (r.nextDouble() - 0.5) * 1.6, cy + 0.2,
                            cz + (r.nextDouble() - 0.5) * 1.6, 0, 0.01, 0);
                }
            }
        }
    }
}
