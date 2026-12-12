package com.arcane.additions.forms;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Supplier;

/** Tells the clients which player is in which form (the model is drawn on the client). */
public final class FormNet {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ArcaneAdditions.MODID, "forms"), () -> VERSION, VERSION::equals, VERSION::equals);

    private FormNet() {}

    public static void init() {
        CHANNEL.registerMessage(0, FormPacket.class, FormPacket::encode, FormPacket::decode, FormPacket::handle);
    }

    /** To the player and everybody who sees the player. */
    public static void broadcast(ServerPlayer p, int form) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new FormPacket(p.getUUID(), form));
    }

    /** To one player only (when it starts seeing another player, or logs in). */
    public static void sendTo(ServerPlayer to, UUID about, int form) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new FormPacket(about, form));
    }

    public static class FormPacket {
        private final UUID id;
        private final int form;

        public FormPacket(UUID id, int form) {
            this.id = id;
            this.form = form;
        }

        public static void encode(FormPacket m, FriendlyByteBuf buf) {
            buf.writeUUID(m.id);
            buf.writeVarInt(m.form);
        }

        public static FormPacket decode(FriendlyByteBuf buf) {
            return new FormPacket(buf.readUUID(), buf.readVarInt());
        }

        public static void handle(FormPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> FormClientData.set(m.id, m.form));
            ctx.get().setPacketHandled(true);
        }
    }
}
