package com.example.isekaistatus.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** ใช้สำหรับวาดโมเดลคริสตัลขนาดใหญ่ (ข้อมูลทีมเก็บใน SpawnCrystalData) */
public class SpawnCrystalBlockEntity extends BlockEntity {
    public SpawnCrystalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SPAWN_CRYSTAL_BE.get(), pos, state);
    }

    public CrystalType getCrystalType() {
        return getBlockState().getBlock() instanceof SpawnCrystalBlock b ? b.getCrystalType() : CrystalType.FANTASY;
    }

    /** โมเดลใหญ่กว่า 1 บล็อก (เศษเหล็กลอยห่างได้ถึง ~3 บล็อก) ต้องขยายกรอบไม่ให้หายตอนมองมุมขอบจอ */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.offset(-4, 0, -4), worldPosition.offset(5, 7, 5));
    }
}
