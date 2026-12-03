package com.example.isekaistatus.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Arena Core ที่ถูกโยน — ตกถึงไหนก็กางออกตรงนั้น */
public class ThrownArenaCore extends ThrowableItemProjectile {
    public ThrownArenaCore(EntityType<? extends ThrownArenaCore> type, Level level) {
        super(type, level);
    }

    public ThrownArenaCore(Level level, LivingEntity owner) {
        super(ModEntities.THROWN_ARENA_CORE.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModEntities.ARENA_CORE_ITEM.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 0, 0, 0);
            level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide || isRemoved()) return;
        if (getOwner() instanceof ServerPlayer owner && owner.hasPermissions(2) && level() instanceof ServerLevel sl) {
            BlockPos ground = findGround(sl, result.getLocation());
            ArenaCoreEntity.deploy(sl, owner, ground, ArenaCoreItem.radius(getItem()), ArenaCoreItem.height(getItem()), ArenaCoreItem.name(getItem()), ArenaCoreItem.preset(getItem()));
        }
        discard();
    }

    /** หาพื้นใต้จุดที่ตก (ลงไปไม่เกิน 24 บล็อก) */
    private static BlockPos findGround(ServerLevel level, Vec3 hit) {
        BlockPos p = BlockPos.containing(hit.x, hit.y + 0.2, hit.z);
        for (int i = 0; i < 24; i++) {
            BlockPos below = p.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return p;
            }
            p = below;
        }
        return BlockPos.containing(hit);
    }
}
