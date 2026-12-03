package com.example.isekaistatus.core;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * เอฟเฟกต์คริสตัลสนามตอนสร้างสนามเสร็จ (ชั่วคราว ~3.5 วินาที)
 * คริสตัลลอยออกจากตัวขึ้นไปข้างบน → แตก → เศษผลึกล้อมเป็นวง → หดหาย (ภาพวาดที่ client)
 */
public class CrystalBurstEntity extends Entity {
    public static final int SHATTER = 30, END = 74;

    public CrystalBurstEntity(EntityType<? extends CrystalBurstEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        CrystalBurstEntity e = new CrystalBurstEntity(ModEntities.CRYSTAL_BURST.get(), level);
        Vec3 look = player.getLookAngle();
        e.setPos(player.getX() + look.x * 0.6, player.getEyeY() - 0.3, player.getZ() + look.z * 0.6);
        level.addFreshEntity(e);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.4f);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        double y = getY() + 2.6;
        if (tickCount == 12) sl.playSound(null, getX(), y, getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.8f);
        if (tickCount == SHATTER) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), y, getZ(), 24, 0.2, 0.2, 0.2, 0.18);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), y, getZ(), 30, 0.6, 0.4, 0.6, 0.3);
            sl.playSound(null, getX(), y, getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9f, 1.2f);
            sl.playSound(null, getX(), y, getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.4f, 1.6f);
        }
        if (tickCount > END) discard();
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        discard(); // เอฟเฟกต์ชั่วคราว ไม่ต้องโหลดกลับมา
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 128 * 128;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
