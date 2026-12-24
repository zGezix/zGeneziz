package com.example.isekaistatus.spawn;

import com.example.isekaistatus.IsekaiStatusMod;
import com.example.isekaistatus.network.ModMessages;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** บอก client ว่าผู้เล่นอยู่โลกไหน (จากคริสตัลของทีม) — ใช้โชว์ตราโลกบน HUD. -1 = ไม่มี */
public class HudWorldS2CPacket {
    public final int type;
    public HudWorldS2CPacket(int type) { this.type = type; }
    public HudWorldS2CPacket(FriendlyByteBuf b) { type = b.readVarInt(); }
    public void toBytes(FriendlyByteBuf b) { b.writeVarInt(type); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.isekaistatus.client.IsekaiHud.setWorld(type));
        ctx.get().setPacketHandled(true);
    }

    @Mod.EventBusSubscriber(modid = IsekaiStatusMod.MOD_ID)
    public static final class Sync {
        private static final Map<UUID, Integer> LAST = new HashMap<>();

        @SubscribeEvent
        public static void onTick(TickEvent.PlayerTickEvent e) {
            if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || (p.tickCount + p.getId()) % 100 != 0) return;
            int t = -1;
            var team = p.getTeam();
            if (team != null) {
                SpawnCrystalData.Entry c = SpawnCrystalData.get(p.server).findForTeam(team.getName(), p.level().dimension(), p.blockPosition());
                if (c != null && c.type != null) t = c.type.ordinal();
            }
            Integer old = LAST.put(p.getUUID(), t);
            if (old == null || old != t) ModMessages.sendToPlayer(new HudWorldS2CPacket(t), p);
        }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { LAST.remove(e.getEntity().getUUID()); }
    }
}
