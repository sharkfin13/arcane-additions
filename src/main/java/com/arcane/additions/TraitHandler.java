package com.arcane.additions;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Traits: every player is born with one trait. A trait raises one stat and, in exchange, lowers a different one
 * by the same amount (or the other way round: the debuff can come first in the text).
 * The amount is 5% to 100% in steps of 5%; when max health is the lowered stat it is at most 95%,
 * so max health never reaches zero.
 * Eating a golden carrot while Regeneration is active removes the trait for good.
 * Stored on the player under Forge's "PlayerPersisted" tag, so it survives death.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class TraitHandler {

    /** A stat that traits can change. */
    private record Stat(String id, String name, Supplier<Attribute> attribute) {
    }

    private static final int HEALTH = 0;
    private static final Stat[] STATS = {
            new Stat("health", "最大体力", () -> Attributes.MAX_HEALTH),
            new Stat("attack", "攻撃力", () -> Attributes.ATTACK_DAMAGE),
            new Stat("attack_speed", "攻撃速度", () -> Attributes.ATTACK_SPEED),
            new Stat("speed", "移動速度", () -> Attributes.MOVEMENT_SPEED),
            new Stat("spell_power", "呪文の威力", AttributeRegistry.SPELL_POWER::get),
            new Stat("spell_resist", "魔法耐性", AttributeRegistry.SPELL_RESIST::get),
            new Stat("max_mana", "最大マナ", AttributeRegistry.MAX_MANA::get),
            new Stat("mana_regen", "マナ回復", AttributeRegistry.MANA_REGEN::get),
            new Stat("cooldown", "クールダウン短縮", AttributeRegistry.COOLDOWN_REDUCTION::get),
            new Stat("cast_time", "詠唱短縮", AttributeRegistry.CAST_TIME_REDUCTION::get),
    };

    private static final String PERSISTED = "PlayerPersisted";
    private static final String KEY_BUFF = "aa_trait_buff";
    private static final String KEY_DEBUFF = "aa_trait_debuff";
    /** The strength in percent (5, 10, ... 100). */
    private static final String KEY_PERCENT = "aa_trait_percent";
    private static final String KEY_DEBUFF_FIRST = "aa_trait_debuff_first";
    private static final String KEY_ROLLED = "aa_trait_rolled";
    /** Set when the trait was removed, so that a new one is not rolled on the next login. */
    private static final String KEY_REMOVED = "aa_trait_removed";

    private static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(PERSISTED, 10)) {
            root.put(PERSISTED, new CompoundTag());
        }
        return root.getCompound(PERSISTED);
    }

    private static UUID modifierId(Stat s) {
        return UUID.nameUUIDFromBytes(("arcane_additions:trait:" + s.id()).getBytes(StandardCharsets.UTF_8));
    }

    private static int percentOf(CompoundTag t) {
        return Math.max(5, Math.min(100, t.getInt(KEY_PERCENT)));
    }

    // ---- rolling ----

    /** Gives the player a random trait: one stat up, a different stat down, the same amount for both. */
    public static void roll(ServerPlayer p) {
        int buff = p.getRandom().nextInt(STATS.length);
        int debuff = p.getRandom().nextInt(STATS.length - 1);
        if (debuff >= buff) debuff++;
        // 20 steps of 5% (5..100); when max health is lowered only 19 steps (5..95).
        int steps = debuff == HEALTH ? 19 : 20;
        CompoundTag t = persisted(p);
        t.putInt(KEY_BUFF, buff);
        t.putInt(KEY_DEBUFF, debuff);
        t.putInt(KEY_PERCENT, (p.getRandom().nextInt(steps) + 1) * 5);
        t.putBoolean(KEY_DEBUFF_FIRST, p.getRandom().nextBoolean());
        t.putBoolean(KEY_ROLLED, true);
        t.putBoolean(KEY_REMOVED, false);
        apply(p);
        announce(p, true);
    }

    private static boolean hasTrait(Player p) {
        CompoundTag t = persisted(p);
        return t.getBoolean(KEY_ROLLED) && !t.getBoolean(KEY_REMOVED)
                && t.getInt(KEY_BUFF) >= 0 && t.getInt(KEY_BUFF) < STATS.length
                && t.getInt(KEY_DEBUFF) >= 0 && t.getInt(KEY_DEBUFF) < STATS.length
                && t.getInt(KEY_PERCENT) > 0;
    }

    /** "A が 20% 上がる代わりに、B が 20% 下がる" (or the debuff first). */
    private static Component describe(Player p) {
        CompoundTag t = persisted(p);
        Stat buff = STATS[t.getInt(KEY_BUFF)];
        Stat debuff = STATS[t.getInt(KEY_DEBUFF)];
        int percent = percentOf(t);
        String up = buff.name() + "が" + percent + "%上がる";
        String down = debuff.name() + "が" + percent + "%下がる";
        String text = t.getBoolean(KEY_DEBUFF_FIRST) ? down + "代わりに、" + up : up + "代わりに、" + down;
        return Component.literal(text);
    }

    private static void announce(ServerPlayer p, boolean fresh) {
        if (!hasTrait(p)) {
            p.sendSystemMessage(Component.literal("体質はありません。").withStyle(ChatFormatting.GRAY));
            return;
        }
        p.sendSystemMessage(Component.literal(fresh ? "体質を授かった:" : "あなたの体質:").withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.literal("  - ").append(describe(p).copy().withStyle(ChatFormatting.YELLOW)));
    }

    // ---- applying ----

    /** Puts the trait's two modifiers on the player (transient, so this is repeated on login and every second). */
    private static void apply(ServerPlayer p) {
        boolean has = hasTrait(p);
        CompoundTag t = persisted(p);
        int buff = has ? t.getInt(KEY_BUFF) : -1;
        int debuff = has ? t.getInt(KEY_DEBUFF) : -1;
        double amount = has ? percentOf(t) / 100.0 : 0;
        for (int i = 0; i < STATS.length; i++) {
            double value = i == buff ? amount : (i == debuff ? -amount : 0);
            // Max health must never reach zero, whatever the stored value says.
            if (i == HEALTH && value < -0.95) value = -0.95;
            setModifier(p, STATS[i], value);
        }
    }

    private static void setModifier(ServerPlayer p, Stat stat, double amount) {
        AttributeInstance inst = p.getAttribute(stat.attribute().get());
        if (inst == null) return;
        UUID id = modifierId(stat);
        AttributeModifier existing = inst.getModifier(id);
        if (amount == 0) {
            if (existing != null) inst.removeModifier(id);
            return;
        }
        if (existing != null) {
            if (existing.getAmount() == amount) return;
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, "aa_trait_" + stat.id(), amount,
                AttributeModifier.Operation.MULTIPLY_BASE));
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
    }

    // ---- events ----

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!persisted(sp).getBoolean(KEY_ROLLED)) {
            roll(sp);
        } else {
            apply(sp);
            if (hasTrait(sp)) announce(sp, false);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) apply(sp);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        CompoundTag old = e.getOriginal().getPersistentData();
        if (old.contains(PERSISTED, 10)) {
            e.getEntity().getPersistentData().put(PERSISTED, old.getCompound(PERSISTED).copy());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp)) return;
        if (sp.level().getGameTime() % 20 == 0) apply(sp);
    }

    /** Eating a golden carrot while Regeneration is active makes you lose your trait. */
    @SubscribeEvent
    public static void onEatCarrot(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().isClientSide) return;
        if (!e.getItem().is(Items.GOLDEN_CARROT) || !p.hasEffect(MobEffects.REGENERATION)) return;
        if (!hasTrait(p)) {
            p.sendSystemMessage(Component.literal("消せる体質がありません。").withStyle(ChatFormatting.GRAY));
            return;
        }
        Component lost = describe(p);
        persisted(p).putBoolean(KEY_REMOVED, true);
        apply(p);
        p.sendSystemMessage(Component.literal("体質を失いました: ").withStyle(ChatFormatting.GOLD)
                .append(lost.copy().withStyle(ChatFormatting.YELLOW)));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("traits")
                .executes(ctx -> {
                    announce(ctx.getSource().getPlayerOrException(), false);
                    return 1;
                })
                .then(Commands.literal("reroll").requires(s -> s.hasPermission(2))
                        .executes(ctx -> {
                            roll(ctx.getSource().getPlayerOrException());
                            return 1;
                        })));
    }
}
