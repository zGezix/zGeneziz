package com.example.isekaistatus.network;

import com.example.isekaistatus.IsekaiStatusMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModMessages {
    private static final String PROTOCOL = "14";
    private static SimpleChannel INSTANCE;
    private static int packetId = 0;
    private static int id() { return packetId++; }

    public static void register() {
        SimpleChannel net = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation(IsekaiStatusMod.MOD_ID, "messages"))
                .networkProtocolVersion(() -> PROTOCOL)
                .clientAcceptedVersions(PROTOCOL::equals)
                .serverAcceptedVersions(PROTOCOL::equals)
                .simpleChannel();
        INSTANCE = net;

        net.messageBuilder(CrystalInfoS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(CrystalInfoS2CPacket::new)
                .encoder(CrystalInfoS2CPacket::toBytes)
                .consumerMainThread(CrystalInfoS2CPacket::handle)
                .add();

        net.messageBuilder(ArenaPlayersS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ArenaPlayersS2CPacket::new)
                .encoder(ArenaPlayersS2CPacket::toBytes)
                .consumerMainThread(ArenaPlayersS2CPacket::handle)
                .add();

        net.messageBuilder(PhoneDataS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(PhoneDataS2CPacket::new)
                .encoder(PhoneDataS2CPacket::toBytes)
                .consumerMainThread(PhoneDataS2CPacket::handle)
                .add();

        net.messageBuilder(PhoneActionC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(PhoneActionC2SPacket::new)
                .encoder(PhoneActionC2SPacket::toBytes)
                .consumerMainThread(PhoneActionC2SPacket::handle)
                .add();

        net.messageBuilder(CoreConfigS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(CoreConfigS2CPacket::new)
                .encoder(CoreConfigS2CPacket::toBytes)
                .consumerMainThread(CoreConfigS2CPacket::handle)
                .add();

        net.messageBuilder(BurstChargesS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(BurstChargesS2CPacket::new)
                .encoder(BurstChargesS2CPacket::toBytes)
                .consumerMainThread(BurstChargesS2CPacket::handle)
                .add();

        net.messageBuilder(BurstC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(BurstC2SPacket::new)
                .encoder(BurstC2SPacket::toBytes)
                .consumerMainThread(BurstC2SPacket::handle)
                .add();

        net.messageBuilder(CrystalTeamC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(CrystalTeamC2SPacket::new)
                .encoder(CrystalTeamC2SPacket::toBytes)
                .consumerMainThread(CrystalTeamC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.DatapadOpC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.datapad.DatapadOpC2SPacket::new)
                .encoder(com.example.isekaistatus.datapad.DatapadOpC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.DatapadOpC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.DatapadStateS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.datapad.DatapadStateS2CPacket::new)
                .encoder(com.example.isekaistatus.datapad.DatapadStateS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.DatapadStateS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.DatapadEventS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.datapad.DatapadEventS2CPacket::new)
                .encoder(com.example.isekaistatus.datapad.DatapadEventS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.DatapadEventS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.CallStateS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.datapad.CallStateS2CPacket::new)
                .encoder(com.example.isekaistatus.datapad.CallStateS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.CallStateS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.ImageUploadC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.datapad.ImageUploadC2SPacket::new)
                .encoder(com.example.isekaistatus.datapad.ImageUploadC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.ImageUploadC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.ImageReqC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.datapad.ImageReqC2SPacket::new)
                .encoder(com.example.isekaistatus.datapad.ImageReqC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.ImageReqC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.ImageDataS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.datapad.ImageDataS2CPacket::new)
                .encoder(com.example.isekaistatus.datapad.ImageDataS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.ImageDataS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.hologram.HologramOpenS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.hologram.HologramOpenS2CPacket::new)
                .encoder(com.example.isekaistatus.hologram.HologramOpenS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.hologram.HologramOpenS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.hologram.HologramSaveC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.hologram.HologramSaveC2SPacket::new)
                .encoder(com.example.isekaistatus.hologram.HologramSaveC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.hologram.HologramSaveC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.network.DeathFxS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.network.DeathFxS2CPacket::new)
                .encoder(com.example.isekaistatus.network.DeathFxS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.network.DeathFxS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.hologram.HoloAssetUploadC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.hologram.HoloAssetUploadC2SPacket::new)
                .encoder(com.example.isekaistatus.hologram.HoloAssetUploadC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.hologram.HoloAssetUploadC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.hologram.HoloAssetReqC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.hologram.HoloAssetReqC2SPacket::new)
                .encoder(com.example.isekaistatus.hologram.HoloAssetReqC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.hologram.HoloAssetReqC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.hologram.HoloAssetDataS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.hologram.HoloAssetDataS2CPacket::new)
                .encoder(com.example.isekaistatus.hologram.HoloAssetDataS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.hologram.HoloAssetDataS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.datapad.ScanResultS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.datapad.ScanResultS2CPacket::new)
                .encoder(com.example.isekaistatus.datapad.ScanResultS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.datapad.ScanResultS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.cutscene.CutsceneS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.cutscene.CutsceneS2CPacket::new)
                .encoder(com.example.isekaistatus.cutscene.CutsceneS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.cutscene.CutsceneS2CPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.cutscene.CutsceneC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(com.example.isekaistatus.cutscene.CutsceneC2SPacket::new)
                .encoder(com.example.isekaistatus.cutscene.CutsceneC2SPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.cutscene.CutsceneC2SPacket::handle)
                .add();

        net.messageBuilder(com.example.isekaistatus.spawn.HudWorldS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(com.example.isekaistatus.spawn.HudWorldS2CPacket::new)
                .encoder(com.example.isekaistatus.spawn.HudWorldS2CPacket::toBytes)
                .consumerMainThread(com.example.isekaistatus.spawn.HudWorldS2CPacket::handle)
                .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        INSTANCE.sendToServer(message);
    }

    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
