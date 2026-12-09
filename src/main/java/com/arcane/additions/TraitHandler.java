package com.arcane.additions;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Rolls and applies the passive traits (constitutions). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class TraitHandler {
    private static final UUID PAWN_MANA = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d4e01");
    private static final UUID PAWN_POWER = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d4e02");
    private static final UUID LONE_POWER = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d4e03");

    // runtime state keys (stored on the player, not persisted on purpose)
    private static final String ACC_LAST = "aa_acc_last";
    private static final String ACC_STACK = "aa_acc_stack";
    private static final String STILL_TICKS = "aa_still_ticks";
    private static final String LAST_X = "aa_last_x";
    private static final String LAST_Z = "aa_last_z";
    private static final String LEDGER = "aa_ledger";

    // ---- rolling and announcing ----

    /** 50% to get a trait; if you got one, 50% to get a second one. */
    public static void roll(ServerPlayer p, boolean force) {
        if (!force && Trait.rolled(p)) return;
        Trait.setRolled(p, true);
        RandomSource r = p.getRandom();
        List<Trait> pool = new ArrayList<>(List.of(Trait.values()));
        Collections.shuffle(pool, new java.util.Random(r.nextLong()));
        List<Trait> got = new ArrayList<>();
        if (r.nextFloat() < 0.5f) {
            got.add(pool.get(0));
            if (r.nextFloat() < 0.5f) {
                got.add(pool.get(1));
            }
        }
        Trait.set(p, got);
        announce(p, true);
    }

    /** Shows the player's traits as text: a big title when newly rolled, plus a chat list with descriptions. */
    private static void announce(ServerPlayer p, boolean fresh) {
        List<Trait> list = Trait.get(p);
        if (fresh) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 25));
            if (list.isEmpty()) {
                p.connection.send(new ClientboundSetSubtitleTextPacket(
                        Component.translatable("ui.arcane_additions.trait_none").withStyle(ChatFormatting.GRAY)));
                p.connection.send(new ClientboundSetTitleTextPacket(
                        Component.translatable("ui.arcane_additions.trait_none_title").withStyle(ChatFormatting.GRAY)));
            } else {
                p.connection.send(new ClientboundSetSubtitleTextPacket(
                        Component.translatable("ui.arcane_additions.trait_gain_subtitle").withStyle(ChatFormatting.YELLOW)));
                p.connection.send(new ClientboundSetTitleTextPacket(names(list).withStyle(ChatFormatting.GOLD)));
            }
        }
        if (list.isEmpty()) {
            if (fresh) {
                p.sendSystemMessage(Component.translatable("ui.arcane_additions.trait_none"));
            }
            return;
        }
        p.sendSystemMessage(Component.translatable(fresh ? "ui.arcane_additions.trait_gain" : "ui.arcane_additions.trait_header",
                names(list)).withStyle(ChatFormatting.GOLD));
        for (Trait t : list) {
            p.sendSystemMessage(Component.literal("  - ").append(t.displayName().withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(": ")).append(t.description().withStyle(ChatFormatting.GRAY)));
        }
    }

    private static MutableComponent names(List<Trait> traits) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < traits.size(); i++) {
            if (i > 0) out.append(Component.literal(", "));
            out.append(traits.get(i).displayName());
        }
        return out;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            if (Trait.rolled(sp)) {
                announce(sp, false);
            } else {
                roll(sp, false);
            }
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        // Make sure the traits survive death (Forge normally copies this tag already).
        CompoundTag old = e.getOriginal().getPersistentData();
        if (old.contains("PlayerPersisted", 10)) {
            e.getEntity().getPersistentData().put("PlayerPersisted", old.getCompound("PlayerPersisted").copy());
        }
    }

    // ---- commands ----

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("traits")
                .executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (Trait.get(p).isEmpty()) {
                        p.sendSystemMessage(Component.translatable("ui.arcane_additions.trait_list_empty"));
                    } else {
                        announce(p, false);
                    }
                    return 1;
                })
                .then(Commands.literal("reroll").requires(s -> s.hasPermission(2))
                        .executes(ctx -> {
                            roll(ctx.getSource().getPlayerOrException(), true);
                            return 1;
                        }))
                .then(Commands.literal("give").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "id");
                                    for (Trait t : Trait.values()) {
                                        if (t.id.equals(id)) {
                                            List<Trait> list = new ArrayList<>(Trait.get(p));
                                            if (!list.contains(t)) list.add(t);
                                            Trait.set(p, list);
                                            Trait.setRolled(p, true);
                                            announce(p, true);
                                            return 1;
                                        }
                                    }
                                    return 0;
                                }))));
    }

    // ---- per tick ----

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        CompoundTag t = p.getPersistentData();

        // Still: count the ticks spent standing still.
        if (Trait.has(p, Trait.STILL)) {
            double dx = p.getX() - t.getDouble(LAST_X);
            double dz = p.getZ() - t.getDouble(LAST_Z);
            t.putDouble(LAST_X, p.getX());
            t.putDouble(LAST_Z, p.getZ());
            if (dx * dx + dz * dz > 0.0004) {
                t.putInt(STILL_TICKS, 0);
            } else {
                t.putInt(STILL_TICKS, t.getInt(STILL_TICKS) + 1);
            }
        }

        if (now % 20 != 0) return;

        // Pawn: less max mana, more power.
        boolean pawn = Trait.has(p, Trait.PAWN);
        setModifier(p, AttributeRegistry.MAX_MANA.get(), PAWN_MANA, "aa_pawn_mana",
                pawn ? -0.30 : 0, AttributeModifier.Operation.MULTIPLY_TOTAL);
        setModifier(p, AttributeRegistry.SPELL_POWER.get(), PAWN_POWER, "aa_pawn_power",
                pawn ? 0.25 : 0, AttributeModifier.Operation.MULTIPLY_BASE);

        // Lone: stronger alone, weaker in a crowd.
        double lone = 0;
        if (Trait.has(p, Trait.LONE)) {
            List<Player> near = p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(24),
                    o -> o != p && !o.isSpectator() && o.isAlive());
            if (near.isEmpty()) {
                lone = 0.20;
            } else {
                for (Player o : near) {
                    if (o.distanceToSqr(p) <= 8 * 8) {
                        lone = -0.15;
                        break;
                    }
                }
            }
        }
        setModifier(p, AttributeRegistry.SPELL_POWER.get(), LONE_POWER, "aa_lone_power",
                lone, AttributeModifier.Operation.MULTIPLY_BASE);

        // Still: after 2 seconds of standing still, mana comes back faster and faster.
        if (Trait.has(p, Trait.STILL)) {
            int still = t.getInt(STILL_TICKS);
            if (still >= 40) {
                int seconds = Math.min((still - 20) / 20, 10);
                MagicData md = MagicData.getPlayerMagicData(p);
                float max = (float) p.getAttributeValue(AttributeRegistry.MAX_MANA.get());
                float add = max * 0.004f * seconds;
                if (md.getMana() < max && add > 0) {
                    md.setMana(Math.min(max, md.getMana() + add));
                    ArcaneHandler.syncMana(p);
                }
            }
        }
    }

    private static void setModifier(Player p, Attribute attr, UUID id, String name, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(id);
        if (amount == 0) {
            if (existing != null) inst.removeModifier(id);
            return;
        }
        if (existing != null) {
            if (existing.getAmount() == amount) return;
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, name, amount, op));
    }

    // ---- casting ----

    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        CompoundTag t = p.getPersistentData();
        long now = p.level().getGameTime();

        // Accumulate: quick consecutive casts get cheaper (up to 30% off).
        if (Trait.has(p, Trait.ACCUMULATE)) {
            int stack = 0;
            if (now - t.getLong(ACC_LAST) <= 60) {
                stack = Math.min(t.getInt(ACC_STACK) + 1, 5);
            }
            t.putInt(ACC_STACK, stack);
            t.putLong(ACC_LAST, now);
            if (stack > 0) {
                e.setManaCost(Math.round(e.getManaCost() * (1f - 0.06f * stack)));
            }
        }

        // Ledger: banked damage pays up to half of the mana cost.
        if (Trait.has(p, Trait.LEDGER)) {
            float ledger = t.getFloat(LEDGER);
            int cost = e.getManaCost();
            int discount = (int) Math.min(cost * 0.5f, ledger * 0.5f);
            if (discount >= 1) {
                e.setManaCost(cost - discount);
                t.putFloat(LEDGER, Math.max(0f, ledger - discount * 2f));
            }
        }

        // Recoil: the spell is one level stronger, and the cast hurts a little (never lethal).
        if (Trait.has(p, Trait.RECOIL)) {
            e.setSpellLevel(e.getSpellLevel() + 1);
            if (!p.getAbilities().instabuild) {
                float dmg = Math.min(2f + e.getManaCost() * 0.05f, p.getHealth() - 1f);
                if (dmg > 0) {
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().magic(), dmg);
                }
            }
        }
    }

    // ---- dealing damage ----

    /** Ledger: bank the damage you deal. */
    @SubscribeEvent
    public static void onDealDamage(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getSource().getEntity() instanceof Player attacker && attacker != e.getEntity()
                && Trait.has(attacker, Trait.LEDGER)) {
            CompoundTag t = attacker.getPersistentData();
            t.putFloat(LEDGER, Math.min(200f, t.getFloat(LEDGER) + e.getAmount()));
        }
    }
}
