package com.example.isekaistatus.hologram;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** เปิดหน้าตั้งค่าโฮโลแกรม (เซิร์ฟ → client) และใช้เป็นข้อมูลตอนบันทึก (client → เซิร์ฟ ผ่าน HologramSaveC2SPacket) */
public class HologramOpenS2CPacket {
    public final BlockPos pos;
    public final String name;
    public final float radius, scale, yaw, height;
    public final int mode;
    public final boolean showName;
    public boolean hasSkin, hasFig, slim;

    public HologramOpenS2CPacket(BlockPos pos, String name, float radius, float scale, float yaw, float height, int mode, boolean showName) {
        this.pos = pos; this.name = name; this.radius = radius; this.scale = scale; this.yaw = yaw; this.height = height; this.mode = mode; this.showName = showName;
    }

    public HologramOpenS2CPacket(FriendlyByteBuf buf) {
        pos = buf.readBlockPos(); name = buf.readUtf(32);
        radius = buf.readFloat(); scale = buf.readFloat(); yaw = buf.readFloat(); height = buf.readFloat();
        mode = buf.readVarInt(); showName = buf.readBoolean();
        hasSkin = buf.readBoolean(); hasFig = buf.readBoolean(); slim = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos); buf.writeUtf(name, 32);
        buf.writeFloat(radius); buf.writeFloat(scale); buf.writeFloat(yaw); buf.writeFloat(height);
        buf.writeVarInt(mode); buf.writeBoolean(showName);
        buf.writeBoolean(hasSkin); buf.writeBoolean(hasFig); buf.writeBoolean(slim);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.example.isekaistatus.client.HologramScreen.open(this));
        ctx.get().setPacketHandled(true);
    }
}
