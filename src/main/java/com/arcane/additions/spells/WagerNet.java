package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** The two messages of the Time Wager: "open the time screen" (to the player) and "this is the time I chose" (back to the server). */
public final class WagerNet {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ArcaneAdditions.MODID, "wager"), () -> VERSION, VERSION::equals, VERSION::equals);

    private WagerNet() {}

    public static void init() {
        CHANNEL.registerMessage(0, OpenPacket.class, (m, b) -> {}, b -> new OpenPacket(), OpenPacket::handle);
        CHANNEL.registerMessage(1, SetPacket.class, SetPacket::encode, SetPacket::decode, SetPacket::handle);
    }

    public static void openScreen(ServerPlayer to) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new OpenPacket());
    }

    public static class OpenPacket {
        public static void handle(OpenPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WagerScreen.open()));
            ctx.get().setPacketHandled(true);
        }
    }

    public static class SetPacket {
        private final int seconds;

        public SetPacket(int seconds) {
            this.seconds = seconds;
        }

        public static void encode(SetPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.seconds);
        }

        public static SetPacket decode(FriendlyByteBuf buf) {
            return new SetPacket(buf.readVarInt());
        }

        public static void handle(SetPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) WagerHandler.choose(p, m.seconds);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
