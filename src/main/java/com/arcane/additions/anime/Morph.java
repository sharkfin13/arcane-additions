package com.arcane.additions.anime;

import com.arcane.additions.AddonAttributes;
import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.forms.FormState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Server side of the transformations of the hero jutsu. A transformation ends by time, on death and on logout, so that
 * nothing is carried into the next fight. The size goes through FormSizeHandler (Pehkui); the look is drawn by the
 * clients (see anime/client/MorphRenderer).
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public final class Morph {
    private record State(MorphData.Look look, long end, float scale) {}

    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ArcaneAdditions.MODID, "morph"), () -> VERSION, VERSION::equals, VERSION::equals);

    static {
        CHANNEL.registerMessage(0, Packet.class, Packet::encode, Packet::decode, Packet::handle);
    }

    private Morph() {}

    /** Called once at start-up so that the channel exists on both sides. */
    public static void init() {}

    public static float scaleOf(Player p) {
        State s = ACTIVE.get(p.getUUID());
        return s == null ? 1F : s.scale;
    }

    static void start(LivingEntity c, String kind, int ticks, LivingEntity target) {
        if (!(c instanceof ServerPlayer p)) return;
        boolean toga = kind.equals("toga");
        if (toga && (target == null || target == p)) return;
        float trait = AddonAttributes.size(p);
        float want = switch (kind) {
            case "giant" -> 4.0F;
            case "ape" -> 2.2F;
            case "dragon" -> 1.8F;
            case "toga" -> Math.max(0.5F, Math.min(2.0F, target.getBbHeight() / 1.8F / trait));
            default -> 1F;
        };
        float scale = fit(p, want, trait);
        if (scale < want - 0.05F) {
            p.displayClientMessage(Component.literal("§eせまいので、大きくなりきれない"), true);
        }
        String type = "";
        UUID id = new UUID(0, 0);
        int entity = 0;
        String name = "";
        if (toga) {
            type = String.valueOf(EntityType.getKey(target.getType()));
            id = target.getUUID();
            entity = target.getId();
            name = target instanceof Player t ? t.getGameProfile().getName() : "";
        }
        // the older forms would draw over this one
        if (FormState.current(p) != FormState.NONE) FormState.clear(p);
        MorphData.Look look = new MorphData.Look(kind, type, id, entity, name);
        ACTIVE.put(p.getUUID(), new State(look, p.level().getGameTime() + ticks, scale));
        broadcast(p, look);
    }

    /** The biggest size up to the wanted one at which the player is not stuck in blocks. */
    private static float fit(ServerPlayer p, float want, float trait) {
        for (float s = want; s > 1.05F; s -= 0.25F) {
            double half = 0.3 * s * trait, height = 1.8 * s * trait;
            AABB box = new AABB(p.getX() - half, p.getY() + 0.01, p.getZ() - half, p.getX() + half, p.getY() + height, p.getZ() + half);
            if (p.level().noCollision(p, box)) return s;
        }
        return Math.min(want, 1F);
    }

    private static void end(ServerPlayer p) {
        if (ACTIVE.remove(p.getUUID()) != null) broadcast(p, none());
    }

    private static MorphData.Look none() {
        return new MorphData.Look("", "", new UUID(0, 0), 0, "");
    }

    private static void broadcast(ServerPlayer p, MorphData.Look look) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new Packet(p.getUUID(), look));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        State s = ACTIVE.get(p.getUUID());
        if (s == null) return;
        if (p.level().getGameTime() >= s.end || s.end - p.level().getGameTime() > 20 * 600) end(p);
        else if (p.tickCount % 40 == 0) broadcast(p, s.look);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
            State s = ACTIVE.get(target.getUUID());
            if (s != null) CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), new Packet(target.getUUID(), s.look));
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        ACTIVE.clear();
    }

    private record Packet(UUID who, MorphData.Look look) {
        static void encode(Packet m, FriendlyByteBuf buf) {
            buf.writeUUID(m.who);
            buf.writeUtf(m.look.kind());
            buf.writeUtf(m.look.type());
            buf.writeUUID(m.look.target());
            buf.writeVarInt(m.look.targetId());
            buf.writeUtf(m.look.name());
        }

        static Packet decode(FriendlyByteBuf buf) {
            return new Packet(buf.readUUID(), new MorphData.Look(buf.readUtf(), buf.readUtf(), buf.readUUID(), buf.readVarInt(), buf.readUtf()));
        }

        static void handle(Packet m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> MorphData.set(m.who, m.look));
            ctx.get().setPacketHandled(true);
        }
    }
}
