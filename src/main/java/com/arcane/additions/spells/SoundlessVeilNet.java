package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Tells a client where the silent zones of its dimension are. */
public final class SoundlessVeilNet {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ArcaneAdditions.MODID, "veil"), () -> VERSION, VERSION::equals, VERSION::equals);

    private SoundlessVeilNet() {}

    public static void init() {
        CHANNEL.registerMessage(0, ZonesPacket.class, ZonesPacket::encode, ZonesPacket::decode, ZonesPacket::handle);
    }

    public static void send(ServerPlayer to, List<Entry> zones) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new ZonesPacket(zones));
    }

    /** follow: the zone of a Soundless Cloak (it moves with its wearer and is only about sounds that come from the wearer). */
    public record Entry(String dim, double x, double y, double z, float radius, boolean follow) {}

    public static class ZonesPacket {
        private final List<Entry> zones;

        public ZonesPacket(List<Entry> zones) {
            this.zones = zones;
        }

        public static void encode(ZonesPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.zones.size());
            for (Entry e : m.zones) {
                buf.writeUtf(e.dim());
                buf.writeDouble(e.x());
                buf.writeDouble(e.y());
                buf.writeDouble(e.z());
                buf.writeFloat(e.radius());
                buf.writeBoolean(e.follow());
            }
        }

        public static ZonesPacket decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            List<Entry> list = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                list.add(new Entry(buf.readUtf(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readBoolean()));
            }
            return new ZonesPacket(list);
        }

        public static void handle(ZonesPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> SoundlessVeilClientData.set(m.zones));
            ctx.get().setPacketHandled(true);
        }
    }
}
