package com.example.isekaistatus.spawn;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, IsekaiStatusMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IsekaiStatusMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, IsekaiStatusMod.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IsekaiStatusMod.MOD_ID);

    public static final Map<CrystalType, RegistryObject<Block>> CRYSTALS = new EnumMap<>(CrystalType.class);
    public static final Map<CrystalType, RegistryObject<Item>> CRYSTAL_ITEMS = new EnumMap<>(CrystalType.class);

    static {
        for (CrystalType type : CrystalType.values()) {
            String name = "crystal_" + type.id;
            RegistryObject<Block> block = BLOCKS.register(name, () -> new SpawnCrystalBlock(type,
                    BlockBehaviour.Properties.of()
                            .mapColor(mapColor(type))
                            .strength(-1.0F, 3600000.0F)   // ขุดไม่ได้ (เหมือน bedrock) ยกเว้นโหมด creative
                            .noLootTable()
                            .noOcclusion()
                            .lightLevel(s -> 12)
                            .pushReaction(PushReaction.BLOCK)
                            .isValidSpawn((s, g, p, e) -> false)
                            .sound(type == CrystalType.CYBER ? SoundType.NETHERITE_BLOCK
                                    : type == CrystalType.MONSTER ? SoundType.DEEPSLATE : SoundType.AMETHYST)));
            CRYSTALS.put(type, block);
            CRYSTAL_ITEMS.put(type, ITEMS.register(name,
                    () -> new BlockItem(block.get(), new Item.Properties().rarity(Rarity.EPIC))));
        }
    }

    /** ส่วนบนล่องหนของคริสตัล (ทำให้ hitbox สูงเท่าตัวคริสตัล) — ไม่มีไอเทม */
    public static final RegistryObject<Block> CRYSTAL_PART = BLOCKS.register("crystal_part", () -> new SpawnCrystalPartBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((s, g, p, e) -> false)
                    .isSuffocating((s, g, p) -> false)
                    .isViewBlocking((s, g, p) -> false)
                    .sound(SoundType.AMETHYST)));

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<Block> HOLOGRAM = BLOCKS.register("hologram_projector",
            () -> new com.example.isekaistatus.hologram.HologramBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .strength(3f, 1200f).noOcclusion().lightLevel(st -> 7).sound(net.minecraft.world.level.block.SoundType.METAL)));
    public static final RegistryObject<Item> HOLOGRAM_ITEM = ITEMS.register("hologram_projector",
            () -> new net.minecraft.world.item.BlockItem(HOLOGRAM.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<com.example.isekaistatus.hologram.HologramBlockEntity>> HOLOGRAM_BE =
            BLOCK_ENTITIES.register("hologram_projector", () -> BlockEntityType.Builder.of(com.example.isekaistatus.hologram.HologramBlockEntity::new,
                    HOLOGRAM.get()).build(null));

    public static final RegistryObject<BlockEntityType<SpawnCrystalBlockEntity>> SPAWN_CRYSTAL_BE =
            BLOCK_ENTITIES.register("spawn_crystal", () -> BlockEntityType.Builder.of(SpawnCrystalBlockEntity::new,
                    CRYSTALS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

    /** คริสตัลสนาม — เครื่องมือจัดการสนามประลอง (แทนโทรศัพท์) */
    public static final RegistryObject<Item> DATAPAD = ITEMS.register("datapad",
            () -> new com.example.isekaistatus.datapad.DatapadItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static final RegistryObject<Item> ARENA_CRYSTAL = ITEMS.register("arena_crystal",
            () -> new com.example.isekaistatus.phone.ArenaCrystalItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.isekaistatus"))
            .icon(() -> new ItemStack(CRYSTAL_ITEMS.get(CrystalType.FANTASY).get()))
            .displayItems((params, output) -> {
                output.accept(com.example.isekaistatus.core.ModEntities.ARENA_CORE_ITEM.get());
                output.accept(ARENA_CRYSTAL.get());
                output.accept(DATAPAD.get());
                output.accept(HOLOGRAM_ITEM.get());
                CRYSTAL_ITEMS.values().forEach(i -> output.accept(i.get()));
            })
            .build());

    private static MapColor mapColor(CrystalType t) {
        return switch (t) {
            case CYBER -> MapColor.COLOR_CYAN;
            case FANTASY -> MapColor.COLOR_PINK;
            case DEMON -> MapColor.COLOR_RED;
            case MONSTER -> MapColor.STONE;
        };
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
    }

    private ModBlocks() {}
}
