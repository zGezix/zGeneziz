package com.example.isekaistatus.core;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.spawn.ModBlocks;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, IsekaiStatusMod.MOD_ID);

    public static final RegistryObject<EntityType<ThrownArenaCore>> THROWN_ARENA_CORE = ENTITIES.register("thrown_arena_core",
            () -> EntityType.Builder.<ThrownArenaCore>of(ThrownArenaCore::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(5).build("thrown_arena_core"));

    public static final RegistryObject<EntityType<ArenaCoreEntity>> ARENA_CORE = ENTITIES.register("arena_core",
            () -> EntityType.Builder.<ArenaCoreEntity>of(ArenaCoreEntity::new, MobCategory.MISC)
                    .sized(1.4f, 0.8f).clientTrackingRange(16).updateInterval(20).fireImmune().build("arena_core"));

    public static final RegistryObject<EntityType<CrystalBurstEntity>> CRYSTAL_BURST = ENTITIES.register("crystal_burst",
            () -> EntityType.Builder.<CrystalBurstEntity>of(CrystalBurstEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(20).fireImmune().noSave().build("crystal_burst"));

    public static final RegistryObject<EntityType<BurstShatterEntity>> BURST_SHATTER = ENTITIES.register("burst_shatter",
            () -> EntityType.Builder.<BurstShatterEntity>of(BurstShatterEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(10).updateInterval(20).fireImmune().noSave().build("burst_shatter"));

    public static final RegistryObject<Item> ARENA_CORE_ITEM = ModBlocks.ITEMS.register("arena_core",
            () -> new ArenaCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }

    private ModEntities() {}
}
