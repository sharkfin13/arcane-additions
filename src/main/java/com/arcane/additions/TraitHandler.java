package com.arcane.additions;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Traits: a player is born with no trait, one trait (50%), or two traits (another 50% after the first).
 * A trait raises one stat and, in exchange, lowers a different one (the debuff can come first in the text).
 * The two amounts are rolled separately: the raised stat 25% to 200% (up to its own limit), the lowered one 50% to 100%
 * (and never past its own limit: max health at most -95%, height -50%, mining speed -90%, field of view -50%).
 * Both go in steps of 5%.
 * One trait in five trades the lowered stat for an allergy instead (iron, meat, fish or vegetables, see AllergyHandler,
 * or a limit on spells: only one school or only one rarity can be cast, see spellAllowed).
 * Stats: max health, attack, attack speed, movement speed, spell resist, max mana, mana regen, cooldown, cast time,
 * luck, mining speed, height, field of view, and the spell power and magic resist of each of the nine schools.
 * Luck is added (100% = 3 points of luck), every other stat is multiplied.
 * Changing traits (see the Book of Traits): with Regeneration or Weakness already active when you start to eat,
 * pufferfish, golden apples and the enchanted golden apple move the amounts or remove one side (pufferfish with
 * Weakness removes the raised side); a golden carrot with Regeneration removes a whole trait. Rotten flesh, pufferfish
 * and a golden apple, eaten with both Regeneration and Weakness, give one new trait (without a limit on the number).
 * The Amanojaku spell turns every trait inside out for a while (see isFlipped and startFlip).
 * Stored on the player under Forge's "PlayerPersisted" tag, so it survives death.
 * Commands: /traits, /traits help, and (OP) /traits [targets], /traits reroll [0|1|2], /traits reroll targets 0|1|2.
 * Targets are ordinary selectors (@p, @a, @s, @r, a player name).
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class TraitHandler {

    /**
     * A stat that traits can change. An additive stat adds (percent / 100 * 3) instead of multiplying. buffMax and
     * debuffMax are the largest amounts in percent when the stat is raised and when it is lowered.
     */
    private record Stat(String id, String name, Supplier<Attribute> attribute, boolean additive, int buffMax, int debuffMax) {
    }

    /** One trait: stat number raised, stat number lowered (-1 with an allergy or when it was removed), the two amounts in percent, the allergy, and which one is written first. */
    private record Trait(int buff, int debuff, int percent, int debuffPercent, int allergy, boolean debuffFirst) {
    }

    /** Allergies (instead of a lowered stat): 0 none, 1 iron, 2 meat, 3 fish, 4 vegetables. */
    public static final int ALLERGY_IRON = 1, ALLERGY_MEAT = 2, ALLERGY_FISH = 3, ALLERGY_VEGETABLE = 4;
    /**
     * Two more kinds of "allergy" limit which spells can be cast: 5 to 13 allow only the spells of one school (the nine
     * of SCHOOLS, in that order) and 14 to 18 allow only spells of one rarity (common, uncommon, rare, epic, legendary).
     */
    public static final int ALLERGY_SCHOOL_BASE = 5, ALLERGY_RARITY_BASE = 14;
    private static final String[] ALLERGY_TEXT = {"", "鉄アレルギー(鉄を使った物を持てない)",
            "肉アレルギー(食べると毒と空腹)", "魚アレルギー(食べると毒と空腹)",
            "野菜アレルギー(食べると毒と空腹)",
            "属性限定(炎魔法の呪文しか使えない)", "属性限定(氷魔法の呪文しか使えない)", "属性限定(雷魔法の呪文しか使えない)",
            "属性限定(神聖魔法の呪文しか使えない)", "属性限定(エンダー魔法の呪文しか使えない)", "属性限定(血魔法の呪文しか使えない)",
            "属性限定(召喚魔法の呪文しか使えない)", "属性限定(自然魔法の呪文しか使えない)", "属性限定(異界魔法の呪文しか使えない)",
            "レア度限定(コモンの呪文しか使えない)", "レア度限定(アンコモンの呪文しか使えない)", "レア度限定(レアの呪文しか使えない)",
            "レア度限定(エピックの呪文しか使えない)", "レア度限定(レジェンダリーの呪文しか使えない)"};
    /** Chance that a newly rolled trait trades its lowered stat for an allergy. */
    private static final float ALLERGY_CHANCE = 0.2F;

    private static final int HEALTH = 0;
    private static final int MAX_TRAITS = 2;
    /** The smallest amount of the raised stat of a newly rolled trait, in percent. */
    private static final int MIN_PERCENT = 25;
    /** The largest amount of the raised stat, in percent. */
    private static final int MAX_PERCENT = 200;
    /** The lowered stat gets its own amount: DEBUFF_MIN to DEBUFF_MAX percent (and never past the limit of that stat). */
    private static final int DEBUFF_MIN = 50;
    private static final int DEBUFF_MAX = 100;
    // New stats are only ever added at the end: saved traits refer to the stats by their number.
    private static final Stat[] STATS = {
            new Stat("health", "最大体力", () -> Attributes.MAX_HEALTH, false, 200, 95),
            new Stat("attack", "攻撃力", () -> Attributes.ATTACK_DAMAGE, false, 200, 100),
            new Stat("attack_speed", "攻撃速度", () -> Attributes.ATTACK_SPEED, false, 200, 100),
            new Stat("speed", "移動速度", () -> Attributes.MOVEMENT_SPEED, false, 200, 100),
            new Stat("spell_power", "呪文の威力", AttributeRegistry.SPELL_POWER::get, false, 200, 100),
            new Stat("spell_resist", "魔法耐性", AttributeRegistry.SPELL_RESIST::get, false, 200, 100),
            new Stat("max_mana", "最大マナ", AttributeRegistry.MAX_MANA::get, false, 200, 100),
            new Stat("mana_regen", "マナ回復", AttributeRegistry.MANA_REGEN::get, false, 200, 100),
            new Stat("cooldown", "クールダウン短縮", AttributeRegistry.COOLDOWN_REDUCTION::get, false, 200, 100),
            new Stat("cast_time", "詠唱短縮", AttributeRegistry.CAST_TIME_REDUCTION::get, false, 200, 100),
            new Stat("luck", "幸運", () -> Attributes.LUCK, true, 200, 100),
            new Stat("mining", "採掘速度", AddonAttributes.MINING::get, false, 200, 90),
            new Stat("size", "身長", AddonAttributes.SIZE::get, false, 200, 50),
            new Stat("vision", "視界", AddonAttributes.VISION::get, false, 50, 50),
    };
    // Per-school spell power and magic resist (Iron's Spells attributes looked up by name, so a missing one is just skipped).
    private static final String[][] SCHOOLS = {
            {"fire", "炎"}, {"ice", "氷"}, {"lightning", "雷"}, {"holy", "神聖"}, {"ender", "エンダー"},
            {"blood", "血"}, {"evocation", "召喚"}, {"nature", "自然"}, {"eldritch", "異界"},
    };
    private static final Stat[] ALL = buildAll();

    /** The generic spell power (number 4) is gone: it was replaced by the per-school ones. Old traits that used it are dropped. */
    private static final int REMOVED_SPELL_POWER = 4;
    /** The height stat (number 12) can only ever be a lowered stat: it is never rolled as the raised one, and old traits that raised it lose that side. */
    private static final int SIZE_STAT = 12;
    /** The vision stat (number 13) is the same: it can only ever be lowered. */
    private static final int VISION_STAT = 13;

    private static Supplier<Attribute> irons(String name) {
        return () -> ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("irons_spellbooks", name));
    }

    private static Stat[] buildAll() {
        List<Stat> l = new ArrayList<>(List.of(STATS));
        for (String[] sc : SCHOOLS) {
            l.add(new Stat(sc[0] + "_power", sc[1] + "魔法の威力", irons(sc[0] + "_spell_power"), false, 200, 100));
        }
        for (String[] sc : SCHOOLS) {
            l.add(new Stat(sc[0] + "_resist", sc[1] + "魔法の耐性", irons(sc[0] + "_magic_resist"), false, 200, 100));
        }
        return l.toArray(new Stat[0]);
    }

    private static final String PERSISTED = "PlayerPersisted";
    private static final String KEY_LIST = "aa_traits_v2";
    private static final String KEY_SLOTS = "aa_traits_v2_slots";
    private static final String KEY_ROLLED = "aa_traits_v2_rolled";
    /** The game time until which the Amanojaku spell is on (0 = it is not). */
    private static final String KEY_FLIP = "aa_amanojaku_until";
    /** Memory Bookmark: slot number -> the game time until which that trait is sealed. */
    private static final String KEY_SEALS = "aa_trait_seals";
    /** Trait Eater: traits borrowed from others (each with the game time it lasts until). */
    private static final String KEY_BORROWED = "aa_trait_borrowed";
    private static final int MAX_BORROWED = 3;

    private static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(PERSISTED, 10)) {
            root.put(PERSISTED, new CompoundTag());
        }
        return root.getCompound(PERSISTED);
    }

    // ---- storage ----

    private static List<Trait> get(Player p) {
        List<Trait> out = new ArrayList<>();
        ListTag list = persisted(p).getList(KEY_LIST, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            int buff = c.getInt("buff");
            int debuff = c.getInt("debuff");
            int percent = Math.max(5, Math.min(MAX_PERCENT, c.getInt("percent")));
            int allergy = c.getInt("allergy");
            if (allergy < 0 || allergy >= ALLERGY_TEXT.length) continue;
            buff = fixBuff(buff, allergy);
            boolean buffOk = buff >= 0 && buff < ALL.length && buff != REMOVED_SPELL_POWER;
            boolean debuffOk = debuff >= 0 && debuff < ALL.length && debuff != REMOVED_SPELL_POWER;
            boolean first = c.getBoolean("debuff_first");
            if (allergy > 0) {
                // an allergy instead of a lowered stat (the raised side may have been removed)
                if (!buffOk && buff != -1) continue;
                out.add(new Trait(buffOk ? buff : -1, -1, percent, 0, allergy, first));
                continue;
            }
            if (debuff == -1) {
                // a trait whose lowered side was removed
                if (!buffOk) continue;
                out.add(new Trait(buff, -1, percent, 0, 0, first));
                continue;
            }
            if (!debuffOk) continue;
            int debuffPercent0 = c.contains("debuff_percent") ? Math.max(5, Math.min(100, c.getInt("debuff_percent"))) : percent;
            if (buff == -1) {
                // a trait whose raised side was removed
                out.add(new Trait(-1, debuff, percent, debuffPercent0, 0, first));
                continue;
            }
            if (!buffOk || buff == debuff) continue;
            out.add(new Trait(buff, debuff, percent, debuffPercent0, 0, first));
        }
        return out;
    }

    private static void set(Player p, List<Trait> traits) {
        ListTag list = new ListTag();
        for (Trait t : traits) {
            CompoundTag c = new CompoundTag();
            c.putInt("buff", t.buff());
            c.putInt("debuff", t.debuff());
            c.putInt("percent", t.percent());
            c.putInt("debuff_percent", t.debuffPercent());
            c.putInt("allergy", t.allergy());
            c.putBoolean("debuff_first", t.debuffFirst());
            list.add(c);
        }
        persisted(p).put(KEY_LIST, list);
    }

    private static CompoundTag writeTrait(Trait t, long until) {
        CompoundTag c = new CompoundTag();
        c.putInt("buff", t.buff());
        c.putInt("debuff", t.debuff());
        c.putInt("percent", t.percent());
        c.putInt("debuff_percent", t.debuffPercent());
        c.putInt("allergy", t.allergy());
        c.putBoolean("debuff_first", t.debuffFirst());
        c.putLong("until", until);
        return c;
    }

    private static Trait readTrait(CompoundTag c) {
        int buff = c.getInt("buff"), debuff = c.getInt("debuff"), allergy = c.getInt("allergy");
        buff = fixBuff(buff, allergy);
        if (buff < -1 || buff >= ALL.length || debuff < -1 || debuff >= ALL.length || buff == REMOVED_SPELL_POWER
                || debuff == REMOVED_SPELL_POWER || allergy < 0 || allergy >= ALLERGY_TEXT.length) return null;
        if (buff == -1 && debuff == -1 && allergy == 0) return null;
        return new Trait(buff, debuff, Math.max(5, Math.min(MAX_PERCENT, c.getInt("percent"))),
                Math.max(0, Math.min(100, c.getInt("debuff_percent"))), allergy, c.getBoolean("debuff_first"));
    }

    private static boolean isSealed(Player p, int slot) {
        return persisted(p).getCompound(KEY_SEALS).getLong(Integer.toString(slot)) > p.level().getGameTime();
    }

    /** The traits that count right now: the real ones that are not sealed, plus the ones borrowed from others. */
    private static List<Trait> active(Player p) {
        List<Trait> all = get(p);
        List<Trait> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            if (!isSealed(p, i)) out.add(all.get(i));
        }
        long now = p.level().getGameTime();
        ListTag borrowed = persisted(p).getList(KEY_BORROWED, 10);
        for (int i = 0; i < borrowed.size(); i++) {
            CompoundTag c = borrowed.getCompound(i);
            if (c.getLong("until") <= now) continue;
            Trait t = readTrait(c);
            if (t != null) out.add(t);
        }
        return out;
    }

    /** Takes out the seals and borrowed traits that have run out. */
    private static void tidy(Player p) {
        long now = p.level().getGameTime();
        CompoundTag root = persisted(p);
        if (root.contains(KEY_SEALS, 10)) {
            CompoundTag seals = root.getCompound(KEY_SEALS);
            for (String k : new ArrayList<>(seals.getAllKeys())) {
                if (seals.getLong(k) <= now) seals.remove(k);
            }
        }
        if (root.contains(KEY_BORROWED, 9)) {
            ListTag old = root.getList(KEY_BORROWED, 10);
            ListTag keep = new ListTag();
            for (int i = 0; i < old.size(); i++) {
                if (old.getCompound(i).getLong("until") > now) keep.add(old.getCompound(i));
            }
            if (keep.size() != old.size()) root.put(KEY_BORROWED, keep);
        }
    }

    private static UUID modifierId(int slot, Stat s) {
        return UUID.nameUUIDFromBytes(("arcane_additions:trait:" + slot + ":" + s.id()).getBytes(StandardCharsets.UTF_8));
    }

    // ---- rolling ----

    /**
     * The raised side of a trait: the height can never be raised (that side is dropped), and a trait that allows only
     * one school of magic always raises the spell power of that same school (-1, a removed side, stays removed).
     */
    private static int fixBuff(int buff, int allergy) {
        if (allergy >= ALLERGY_SCHOOL_BASE && allergy < ALLERGY_RARITY_BASE && buff != -1) {
            return STATS.length + (allergy - ALLERGY_SCHOOL_BASE);
        }
        return buff == SIZE_STAT || buff == VISION_STAT ? -1 : buff;
    }

    private static Trait randomTrait(ServerPlayer p) {
        int buff, debuff;
        do {
            buff = p.getRandom().nextInt(ALL.length);
        } while (buff == REMOVED_SPELL_POWER || buff == SIZE_STAT || buff == VISION_STAT);
        if (p.getRandom().nextFloat() < ALLERGY_CHANCE) {
            // an allergy instead of a lowered stat
            // six equal parts: iron, meat, fish, vegetables, one school only, one rarity only
            int kind = p.getRandom().nextInt(6);
            int allergy = kind < 4 ? 1 + kind
                    : kind == 4 ? ALLERGY_SCHOOL_BASE + p.getRandom().nextInt(SCHOOLS.length)
                    : ALLERGY_RARITY_BASE + p.getRandom().nextInt(5);
            buff = fixBuff(buff, allergy); // one school only: the spell power of that school is the raised stat
            int maxUp = Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, ALL[buff].buffMax()));
            int upA = MIN_PERCENT + p.getRandom().nextInt((maxUp - MIN_PERCENT) / 5 + 1) * 5;
            return new Trait(buff, -1, upA, 0, allergy, p.getRandom().nextBoolean());
        }
        do {
            debuff = p.getRandom().nextInt(ALL.length);
        } while (debuff == buff || debuff == REMOVED_SPELL_POWER);
        // the raised stat: 25% to its limit (at most 200%); the lowered stat: 50% to 100% (or its own lower limit), in steps of 5%
        int max = Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, ALL[buff].buffMax()));
        int up = MIN_PERCENT + p.getRandom().nextInt((max - MIN_PERCENT) / 5 + 1) * 5;
        int dMax = Math.min(DEBUFF_MAX, ALL[debuff].debuffMax());
        int dMin = Math.min(DEBUFF_MIN, dMax);
        int down = dMin + p.getRandom().nextInt((dMax - dMin) / 5 + 1) * 5;
        return new Trait(buff, debuff, up, down, 0, p.getRandom().nextBoolean());
    }

    /** 50% to get a trait; if you got one, another 50% to get a second one. */
    public static void roll(ServerPlayer p) {
        int count = 0;
        if (p.getRandom().nextFloat() < 0.5f) {
            count = 1;
            if (p.getRandom().nextFloat() < 0.5f) {
                count = 2;
            }
        }
        rollWith(p, count);
    }

    /** Replaces the traits of the player with exactly {@code count} random ones (0 removes all of them). */
    public static void rollWith(ServerPlayer p, int count) {
        List<Trait> traits = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            traits.add(randomTrait(p));
        }
        set(p, traits);
        persisted(p).putBoolean(KEY_ROLLED, true);
        apply(p);
        if (count == 0) {
            p.sendSystemMessage(Component.literal("体質をすべて消しました。").withStyle(ChatFormatting.GRAY));
        } else {
            announce(p, true);
        }
    }

    /** Does this player have the given allergy (ALLERGY_IRON and so on)? */
    public static boolean hasAllergy(Player p, int kind) {
        if (isFlipped(p)) return false; // the Amanojaku spell turns an allergy into nothing at all
        for (Trait t : active(p)) {
            if (t.allergy() == kind) return true;
        }
        return false;
    }

    /**
     * May this player cast this spell? A trait can allow only one school or only one rarity. With several school
     * traits a spell of any of those schools is fine, and the same goes for rarities; both kinds must be satisfied.
     * The Amanojaku spell lifts every limit while it lasts.
     */
    public static boolean spellAllowed(Player p, AbstractSpell spell, int level) {
        if (spell == null || isFlipped(p)) return true;
        boolean anySchool = false, schoolOk = false, anyRarity = false, rarityOk = false;
        for (Trait t : active(p)) {
            int a = t.allergy();
            if (a >= ALLERGY_SCHOOL_BASE && a < ALLERGY_RARITY_BASE) {
                anySchool = true;
                var school = spell.getSchoolType();
                if (school != null && school.getId().getPath().equals(SCHOOLS[a - ALLERGY_SCHOOL_BASE][0])) schoolOk = true;
            } else if (a >= ALLERGY_RARITY_BASE && a < ALLERGY_TEXT.length) {
                anyRarity = true;
                if (spell.getRarity(level).ordinal() == a - ALLERGY_RARITY_BASE) rarityOk = true;
            }
        }
        return (!anySchool || schoolOk) && (!anyRarity || rarityOk);
    }

    /** Why a spell cannot be cast: the limits of the traits, in words. */
    private static String limitText(Player p) {
        StringBuilder sb = new StringBuilder();
        for (Trait t : active(p)) {
            if (t.allergy() >= ALLERGY_SCHOOL_BASE && t.allergy() < ALLERGY_TEXT.length) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append(ALLERGY_TEXT[t.allergy()]);
            }
        }
        return sb.toString();
    }

    @SubscribeEvent
    public static void onSpellPreCast(SpellPreCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        AbstractSpell spell = SpellRegistry.getSpell(e.getSpellId());
        if (spellAllowed(p, spell, e.getSpellLevel())) return;
        e.setCanceled(true);
        if (p instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.literal("体質のせいで、この呪文は使えない: " + limitText(p)).withStyle(ChatFormatting.RED), true);
        }
    }

    /** Memory Bookmark: is there a real trait that is not sealed? */
    public static boolean canSeal(Player p) {
        List<Trait> all = get(p);
        for (int i = 0; i < all.size(); i++) {
            if (!isSealed(p, i)) return true;
        }
        return false;
    }

    /** How heavy the debuff of a trait is (an allergy or a spell limit counts as the heaviest). */
    private static int weight(Trait t) {
        if (t.allergy() > 0) return 1000;
        return t.debuff() >= 0 ? Math.min(t.debuffPercent(), ALL[t.debuff()].debuffMax()) : 0;
    }

    /** Memory Bookmark: seals the unsealed real trait with the heaviest debuff (its buff goes too) and tells which one, or null. */
    public static String sealWorst(ServerPlayer p, int ticks) {
        List<Trait> all = get(p);
        int best = -1;
        for (int i = 0; i < all.size(); i++) {
            if (isSealed(p, i)) continue;
            if (best < 0 || weight(all.get(i)) > weight(all.get(best))) best = i;
        }
        if (best < 0) return null;
        CompoundTag root = persisted(p);
        CompoundTag seals = root.getCompound(KEY_SEALS);
        seals.putLong(Integer.toString(best), p.level().getGameTime() + ticks);
        root.put(KEY_SEALS, seals);
        apply(p);
        return describe(all.get(best));
    }

    /** Gives the caster a trait for a while (at most MAX_BORROWED at the same time, the oldest goes first). */
    private static void borrow(ServerPlayer p, Trait t, int ticks) {
        CompoundTag root = persisted(p);
        ListTag list = root.getList(KEY_BORROWED, 10);
        ListTag next = new ListTag();
        long now = p.level().getGameTime();
        for (int i = 0; i < list.size(); i++) {
            if (list.getCompound(i).getLong("until") > now) next.add(list.getCompound(i));
        }
        while (next.size() >= MAX_BORROWED) next.remove(0);
        next.add(writeTrait(t, now + ticks));
        root.put(KEY_BORROWED, next);
        apply(p);
    }

    /**
     * Trait Eater: eats a trait of the target for a while. From a player it takes one of their real traits (it is
     * sealed on them for the same time and the caster has it instead); from anything else it is a freshly rolled
     * random one. Returns the text of the trait, or null when there was nothing to eat.
     */
    public static String eat(ServerPlayer caster, net.minecraft.world.entity.LivingEntity target, int ticks) {
        if (target instanceof ServerPlayer tp && tp != caster) {
            List<Trait> all = get(tp);
            List<Integer> ok = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) {
                if (!isSealed(tp, i)) ok.add(i);
            }
            if (ok.isEmpty()) return null;
            int idx = ok.get(caster.getRandom().nextInt(ok.size()));
            CompoundTag root = persisted(tp);
            CompoundTag seals = root.getCompound(KEY_SEALS);
            seals.putLong(Integer.toString(idx), tp.level().getGameTime() + ticks);
            root.put(KEY_SEALS, seals);
            apply(tp);
            tp.sendSystemMessage(Component.translatable("ui.arcane_additions.eater.taken").withStyle(ChatFormatting.DARK_RED));
            borrow(caster, all.get(idx), ticks);
            return describe(all.get(idx));
        }
        Trait t = randomTrait(caster);
        borrow(caster, t, ticks);
        return describe(t);
    }

    /** Is the Amanojaku spell on for this player (every buff is a debuff and every debuff a buff)? */
    public static boolean isFlipped(Player p) {
        return persisted(p).getLong(KEY_FLIP) > p.level().getGameTime();
    }

    /** Does this player have at least one trait? (only meaningful on the server) */
    public static boolean hasTraits(Player p) {
        return !active(p).isEmpty();
    }

    /** The Amanojaku spell: for the given ticks the traits of the player are turned inside out. */
    public static void startFlip(ServerPlayer p, int ticks) {
        persisted(p).putLong(KEY_FLIP, p.level().getGameTime() + ticks);
        apply(p);
    }

    /** "バフ: A が 20% 上がる / デバフ: B が 20% 下がる" (or the debuff first), or an allergy as the debuff. */
    private static String describe(Trait t) {
        if (t.buff() < 0) {
            if (t.allergy() > 0) return "デバフ: " + ALLERGY_TEXT[t.allergy()] + "(バフなし)";
            return "デバフ: " + ALL[t.debuff()].name() + "が" + Math.min(t.debuffPercent(), ALL[t.debuff()].debuffMax()) + "%下がる(バフなし)";
        }
        String up = "バフ: " + ALL[t.buff()].name() + "が" + Math.min(t.percent(), ALL[t.buff()].buffMax()) + "%上がる";
        if (t.allergy() > 0) {
            return up + " / デバフ: " + ALLERGY_TEXT[t.allergy()];
        }
        if (t.debuff() < 0) {
            return up + "(デバフなし)";
        }
        String down = "デバフ: " + ALL[t.debuff()].name() + "が" + Math.min(t.debuffPercent(), ALL[t.debuff()].debuffMax()) + "%下がる";
        return t.debuffFirst() ? down + " / " + up : up + " / " + down;
    }

    /** The headings of the trait list, in the order they are shown. */
    private static final String[] CATEGORIES = {"威力", "耐性", "マナ・詠唱", "体・能力"};

    /** Which heading a stat belongs under. */
    private static int category(int stat) {
        if (stat >= STATS.length) return stat < STATS.length + SCHOOLS.length ? 0 : 1;
        String id = ALL[stat].id();
        return switch (id) {
            case "spell_power" -> 0;
            case "spell_resist" -> 1;
            case "max_mana", "mana_regen", "cooldown", "cast_time" -> 2;
            default -> 3;
        };
    }

    /**
     * The traits of a player sorted by kind: a heading for spell power, one for magic resist and so on, one line per
     * stat under it ("炎魔法の威力 +50%"; a stat on more than one trait is added up, "+10% (+30% -20%)"), then the
     * allergies and spell limits. Sealed traits are listed apart and the Amanojaku flip is taken into account.
     */
    private static List<Component> categoryLines(Player p) {
        Map<Integer, List<Integer>> parts = new TreeMap<>();
        List<String> limits = new ArrayList<>();
        boolean flip = isFlipped(p);
        for (Trait t : active(p)) {
            if (t.allergy() > 0) limits.add(ALLERGY_TEXT[t.allergy()]);
            for (int side = 0; side < 2; side++) {
                boolean up = side == 0;
                int i = up ? t.buff() : t.debuff();
                if (i < 0 || i >= ALL.length) continue;
                boolean raised = up != flip;
                Stat st = ALL[i];
                int percent = Math.min(up ? t.percent() : t.debuffPercent(), raised ? st.buffMax() : st.debuffMax());
                parts.computeIfAbsent(i, k -> new ArrayList<>()).add(raised ? percent : -percent);
            }
        }
        List<Component> out = new ArrayList<>();
        for (int cat = 0; cat < CATEGORIES.length; cat++) {
            boolean headed = false;
            for (Map.Entry<Integer, List<Integer>> e : parts.entrySet()) {
                if (category(e.getKey()) != cat) continue;
                if (!headed) {
                    out.add(Component.literal("【" + CATEGORIES[cat] + "】").withStyle(ChatFormatting.AQUA));
                    headed = true;
                }
                int net = 0;
                StringBuilder sb = new StringBuilder();
                for (int v : e.getValue()) {
                    net += v;
                    sb.append(sb.length() == 0 ? "" : " ").append(signed(v));
                }
                String text = "  " + ALL[e.getKey()].name() + " " + signed(net)
                        + (e.getValue().size() > 1 ? " (" + sb + ")" : "");
                if (ALL[e.getKey()].id().equals("luck") && net != 0) {
                    text += net > 0 ? " 敵のドロップと鉱石が増える" : " 敵のドロップが減ることがある";
                }
                ChatFormatting color = net > 0 ? ChatFormatting.GREEN : net < 0 ? ChatFormatting.RED : ChatFormatting.GRAY;
                out.add(Component.literal(text).withStyle(color));
            }
        }
        if (!limits.isEmpty()) {
            out.add(Component.literal("【アレルギー・制限】").withStyle(ChatFormatting.AQUA));
            for (String limit : limits) out.add(Component.literal("  " + limit).withStyle(ChatFormatting.RED));
        }
        List<Trait> own = get(p);
        boolean headed = false;
        for (int i = 0; i < own.size(); i++) {
            if (!isSealed(p, i)) continue;
            if (!headed) {
                out.add(Component.literal("【封印中】").withStyle(ChatFormatting.AQUA));
                headed = true;
            }
            out.add(Component.literal("  " + describe(own.get(i))).withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    private static String signed(int percent) {
        return (percent > 0 ? "+" : percent == 0 ? "±" : "") + percent + "%";
    }

    private static void announce(ServerPlayer p, boolean fresh) {
        if (get(p).isEmpty() && active(p).isEmpty()) {
            p.sendSystemMessage(Component.literal(fresh ? "特別な体質は授からなかった。" : "体質はありません。")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        p.sendSystemMessage(Component.literal(fresh ? "体質を授かった:" : "あなたの体質:").withStyle(ChatFormatting.GOLD));
        if (isFlipped(p)) {
            p.sendSystemMessage(Component.translatable("ui.arcane_additions.amanojaku.on").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        for (Component c : categoryLines(p)) p.sendSystemMessage(c);
    }

    // ---- applying ----

    /** Puts the traits' modifiers on the player (transient, so this is repeated on login and every second). */
    private static void apply(ServerPlayer p) {
        List<Trait> traits = active(p);
        boolean flip = isFlipped(p);
        // the traits of the changing combos have no limit: go over every slot that was ever used (so that the modifiers of
        // a slot that is empty now are taken off)
        int slots = Math.max(traits.size(), persisted(p).getInt(KEY_SLOTS));
        if (traits.size() > persisted(p).getInt(KEY_SLOTS)) persisted(p).putInt(KEY_SLOTS, traits.size());
        for (int slot = 0; slot < slots; slot++) {
            Trait t = slot < traits.size() ? traits.get(slot) : null;
            for (int i = 0; i < ALL.length; i++) {
                double value = 0;
                if (t != null && (i == t.buff() || i == t.debuff())) {
                    boolean up = i == t.buff();
                    // the Amanojaku spell turns the raised stat into a lowered one and the other way round
                    boolean raised = up != flip;
                    Stat s = ALL[i];
                    // never past the limit of the stat on the side it is on now (max health must never reach zero, whatever is stored)
                    int percent = Math.min(up ? t.percent() : t.debuffPercent(), raised ? s.buffMax() : s.debuffMax());
                    double amount = percent / 100.0 * (s.additive() ? 3.0 : 1.0);
                    value = raised ? amount : -amount;
                }
                setModifier(p, slot, ALL[i], value);
            }
        }
    }

    private static void setModifier(ServerPlayer p, int slot, Stat stat, double amount) {
        Attribute attr = stat.attribute().get();
        if (attr == null) return;
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        UUID id = modifierId(slot, stat);
        AttributeModifier existing = inst.getModifier(id);
        if (amount == 0) {
            if (existing != null) inst.removeModifier(id);
            return;
        }
        if (existing != null) {
            if (existing.getAmount() == amount) return;
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, "aa_trait_" + slot + "_" + stat.id(), amount,
                stat.additive() ? AttributeModifier.Operation.ADDITION : AttributeModifier.Operation.MULTIPLY_BASE));
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
    }

    /** The luck the traits of a player add up to, in luck points (negative for bad luck). */
    static double luckPoints(Player p) {
        AttributeInstance inst = p.getAttribute(Attributes.LUCK);
        if (inst == null) return 0;
        double points = 0;
        for (AttributeModifier m : inst.getModifiers()) {
            if (m.getName().startsWith("aa_trait_") && m.getName().endsWith("_luck")) points += m.getAmount();
        }
        return points;
    }

    // ---- the Paper God's Hair ----

    /** The three traits on offer: kept until one is taken, so closing the screen does not roll them again. */
    private static final String KEY_OFFERS = "aa_paper_offers";

    static int traitCount(Player p) {
        return get(p).size();
    }

    static List<String> traitTexts(Player p) {
        List<String> out = new ArrayList<>();
        for (Trait t : get(p)) out.add(describe(t));
        return out;
    }

    private static List<Trait> readOffers(Player p) {
        List<Trait> out = new ArrayList<>();
        ListTag list = persisted(p).getList(KEY_OFFERS, 10);
        for (int i = 0; i < list.size(); i++) {
            Trait t = readTrait(list.getCompound(i));
            if (t != null) out.add(t);
        }
        return out;
    }

    static List<String> paperOffers(ServerPlayer p) {
        List<Trait> offers = readOffers(p);
        if (offers.size() != 3) {
            offers = new ArrayList<>();
            while (offers.size() < 3) {
                Trait t = randomTrait(p);
                if (!offers.contains(t)) offers.add(t);
            }
            ListTag list = new ListTag();
            for (Trait t : offers) list.add(writeTrait(t, 0));
            persisted(p).put(KEY_OFFERS, list);
        }
        List<String> out = new ArrayList<>();
        for (Trait t : offers) out.add(describe(t));
        return out;
    }

    /** Removes the two chosen traits (indices in rising order) and adds the chosen offer. */
    static void paperExchange(ServerPlayer p, List<Integer> remove, int pick) {
        List<Trait> traits = get(p);
        List<Trait> offers = readOffers(p);
        if (remove.size() != 2 || remove.get(1) >= traits.size() || pick < 0 || pick >= offers.size()) return;
        // the seals are by place in the list: move them along with their traits
        CompoundTag old = persisted(p).getCompound(KEY_SEALS);
        CompoundTag seals = new CompoundTag();
        List<Trait> next = new ArrayList<>();
        for (int i = 0; i < traits.size(); i++) {
            if (remove.contains(i)) continue;
            String key = Integer.toString(i);
            if (old.contains(key)) seals.putLong(Integer.toString(next.size()), old.getLong(key));
            next.add(traits.get(i));
        }
        next.add(offers.get(pick));
        persisted(p).put(KEY_SEALS, seals);
        set(p, next);
        persisted(p).remove(KEY_OFFERS);
        apply(p);
        announce(p, true);
    }

    // ---- events ----

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!persisted(sp).getBoolean(KEY_ROLLED)) {
            roll(sp);
        } else {
            apply(sp);
            if (!get(sp).isEmpty()) announce(sp, false);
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
        if (sp.level().getGameTime() % 20 == 0) {
            tidy(sp);
            apply(sp);
            if (persisted(sp).getLong(KEY_FLIP) != 0L && !isFlipped(sp)) {
                persisted(sp).putLong(KEY_FLIP, 0L);
                sp.sendSystemMessage(Component.translatable("ui.arcane_additions.amanojaku.ended").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    /** The mining speed trait: the speed of breaking blocks is multiplied (this event runs on both sides). */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        double m = AddonAttributes.value(e.getEntity(), AddonAttributes.MINING);
        if (m != 1.0D) {
            e.setNewSpeed((float) (e.getNewSpeed() * m));
        }
    }

    // ---- the combinations: an effect that was already active when you started eating + a food ----

    /** What a player had when they started to eat: which of Regeneration (1) and Weakness (2) were active, and the item. */
    private record Start(int mask, Item item) {
    }

    private static final Map<UUID, Start> EFFECTS_AT_START = new ConcurrentHashMap<>();

    /** The ritual of the new trait: rotten flesh (1), pufferfish (2) and a golden apple (4), eaten with Regeneration and Weakness. */
    private static final Map<UUID, long[]> RITUAL = new ConcurrentHashMap<>();
    /** The three foods must all be eaten within this many ticks of the first one. */
    private static final long RITUAL_TICKS = 6000L;

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int mask = (p.hasEffect(MobEffects.REGENERATION) ? 1 : 0) | (p.hasEffect(MobEffects.WEAKNESS) ? 2 : 0);
        EFFECTS_AT_START.put(p.getUUID(), new Start(mask, e.getItem().getItem()));
    }

    @SubscribeEvent
    public static void onCombo(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().isClientSide) return;
        Start st = EFFECTS_AT_START.remove(p.getUUID());
        var item = e.getItem().getItem();
        // only what was started and finished is a combination (an unrelated start never counts for another item)
        if (st == null || st.item() != item) return;
        boolean regen = (st.mask() & 1) != 0, weak = (st.mask() & 2) != 0;
        if (regen && weak && ritualBit(item) != 0) {
            ritual(p, ritualBit(item));
            return;
        }
        if (regen && item == Items.PUFFERFISH) {
            shiftAmounts(p, 5);
        } else if (weak && item == Items.PUFFERFISH) {
            removeBuff(p);
        } else if (weak && item == Items.GOLDEN_APPLE) {
            shiftAmounts(p, -5);
        } else if (regen && item == Items.ENCHANTED_GOLDEN_APPLE) {
            removeDebuff(p);
        }
    }

    private static int ritualBit(Item item) {
        if (item == Items.ROTTEN_FLESH) return 1;
        if (item == Items.PUFFERFISH) return 2;
        if (item == Items.GOLDEN_APPLE) return 4;
        return 0;
    }

    /** Eating rotten flesh, pufferfish and a golden apple with Regeneration and Weakness gives a new trait (no limit on how many). */
    private static void ritual(ServerPlayer p, int bit) {
        long now = p.level().getGameTime();
        long[] r = RITUAL.get(p.getUUID());
        if (r == null || now - r[1] > RITUAL_TICKS) {
            r = new long[]{0L, now};
            RITUAL.put(p.getUUID(), r);
        }
        r[0] |= bit;
        if (r[0] != 7L) {
            p.sendSystemMessage(Component.literal("何かが体の中で動き出した…(" + Long.bitCount(r[0]) + "/3)").withStyle(ChatFormatting.DARK_PURPLE));
            return;
        }
        RITUAL.remove(p.getUUID());
        List<Trait> traits = get(p);
        Trait n = randomTrait(p);
        traits.add(n);
        set(p, traits);
        apply(p);
        p.sendSystemMessage(Component.literal("新しい体質を授かった: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(describe(n)).withStyle(ChatFormatting.YELLOW)));
    }

    /** The amounts of a trait moved by delta percent (the raised and the lowered one), or null when nothing changes. */
    private static Trait shifted(Trait t, int delta) {
        int up = t.percent();
        if (t.buff() >= 0) {
            int cap = Math.min(MAX_PERCENT, ALL[t.buff()].buffMax());
            up = moved(t.percent(), delta, MIN_PERCENT, cap);
        }
        int down = t.debuffPercent();
        if (t.debuff() >= 0) {
            int dCap = Math.min(DEBUFF_MAX, ALL[t.debuff()].debuffMax());
            down = moved(down, delta, Math.min(DEBUFF_MIN, dCap), dCap);
        }
        if (up == t.percent() && down == t.debuffPercent()) return null;
        return new Trait(t.buff(), t.debuff(), up, down, t.allergy(), t.debuffFirst());
    }

    /** value + delta, kept inside min..max, but a value that is already outside is never pushed further out. */
    private static int moved(int value, int delta, int min, int max) {
        int n = value + delta;
        if (delta > 0) return Math.max(value, Math.min(n, max));
        return Math.min(value, Math.max(n, min));
    }

    /** One random trait (that can change) gets its raised and lowered amounts moved by delta percent. */
    private static void shiftAmounts(ServerPlayer p, int delta) {
        List<Trait> traits = get(p);
        List<Integer> ok = new ArrayList<>();
        for (int i = 0; i < traits.size(); i++) {
            Trait c = shifted(traits.get(i), delta);
            if (c == null) continue;
            // raising: only a trait whose raised side can really go up (never one where only the lowered side would get worse)
            if (delta > 0 && c.percent() == traits.get(i).percent()) continue;
            ok.add(i);
        }
        if (ok.isEmpty()) {
            p.sendSystemMessage(Component.literal("変えられる体質がありません(これ以上変えられないか、体質がない)。").withStyle(ChatFormatting.GRAY));
            return;
        }
        int idx = ok.get(p.getRandom().nextInt(ok.size()));
        Trait n = shifted(traits.get(idx), delta);
        traits.set(idx, n);
        set(p, traits);
        apply(p);
        p.sendSystemMessage(Component.literal("体質のバフとデバフの数字が" + (delta > 0 ? "上がり" : "下がり") + "ました(" + (idx + 1) + "番目の体質): ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(describe(n)).withStyle(ChatFormatting.YELLOW)));
    }

    /** One random trait that has a debuff (a lowered stat or an allergy) loses it. */
    private static void removeDebuff(ServerPlayer p) {
        List<Trait> traits = get(p);
        List<Integer> ok = new ArrayList<>();
        for (int i = 0; i < traits.size(); i++) {
            Trait t = traits.get(i);
            if (t.debuff() >= 0 || t.allergy() > 0) ok.add(i);
        }
        if (ok.isEmpty()) {
            p.sendSystemMessage(Component.literal("消せるデバフがありません。").withStyle(ChatFormatting.GRAY));
            return;
        }
        int idx = ok.get(p.getRandom().nextInt(ok.size()));
        Trait t = traits.get(idx);
        Trait n = new Trait(t.buff(), -1, t.percent(), 0, 0, t.debuffFirst());
        if (n.buff() < 0) {
            // nothing is left of it
            traits.remove(idx);
            set(p, traits);
            apply(p);
            p.sendSystemMessage(Component.literal("体質が一つ消えました: ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(describe(t)).withStyle(ChatFormatting.YELLOW)));
            return;
        }
        traits.set(idx, n);
        set(p, traits);
        apply(p);
        p.sendSystemMessage(Component.literal("体質のデバフが消えました: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(describe(n)).withStyle(ChatFormatting.YELLOW)));
    }

    /** One random trait that has a buff loses it (what is left is only the debuff or the allergy). */
    private static void removeBuff(ServerPlayer p) {
        List<Trait> traits = get(p);
        List<Integer> ok = new ArrayList<>();
        for (int i = 0; i < traits.size(); i++) {
            if (traits.get(i).buff() >= 0) ok.add(i);
        }
        if (ok.isEmpty()) {
            p.sendSystemMessage(Component.literal("消せるバフがありません。").withStyle(ChatFormatting.GRAY));
            return;
        }
        int idx = ok.get(p.getRandom().nextInt(ok.size()));
        Trait t = traits.get(idx);
        Trait n = new Trait(-1, t.debuff(), t.percent(), t.debuffPercent(), t.allergy(), t.debuffFirst());
        if (n.debuff() < 0 && n.allergy() == 0) {
            traits.remove(idx);
            set(p, traits);
            apply(p);
            p.sendSystemMessage(Component.literal("体質が一つ消えました: ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(describe(t)).withStyle(ChatFormatting.YELLOW)));
            return;
        }
        traits.set(idx, n);
        set(p, traits);
        apply(p);
        p.sendSystemMessage(Component.literal("体質のバフが消えました: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(describe(n)).withStyle(ChatFormatting.YELLOW)));
    }

    /** Eating a golden carrot while Regeneration is active makes you lose one trait (picked at random). */
    @SubscribeEvent
    public static void onEatCarrot(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().isClientSide) return;
        if (!e.getItem().is(Items.GOLDEN_CARROT) || !p.hasEffect(MobEffects.REGENERATION)) return;
        List<Trait> traits = get(p);
        if (traits.isEmpty()) {
            p.sendSystemMessage(Component.literal("消せる体質がありません。").withStyle(ChatFormatting.GRAY));
            return;
        }
        Trait lost = traits.remove(p.getRandom().nextInt(traits.size()));
        set(p, traits);
        apply(p);
        p.sendSystemMessage(Component.literal("体質を一つ失いました: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(describe(lost)).withStyle(ChatFormatting.YELLOW)));
    }

    // ---- commands ----

    private static void help(CommandSourceStack src) {
        src.sendSuccess(() -> Component.literal("体質コマンド一覧").withStyle(ChatFormatting.GOLD), false);
        String[][] rows = {
                {"/traits", "自分の体質を表示する"},
                {"/traits help", "このコマンド一覧を表示する"},
                {"/traits <対象>", "対象(@p @a @s @r やプレイヤー名)の体質を表示する  ※OP専用"},
                {"/traits reroll", "自分の体質を引き直す(なし50% / 1つ / 2つ)  ※OP専用"},
                {"/traits reroll 0", "自分の体質をすべて消す  ※OP専用"},
                {"/traits reroll 1", "自分にランダムな体質を1つだけ付ける  ※OP専用"},
                {"/traits reroll 2", "自分にランダムな体質を2つ付ける  ※OP専用"},
                {"/traits reroll <対象> <0|1|2>", "対象全員に同じことをする(例: /traits reroll @a 1)  ※OP専用"},
        };
        for (String[] r : rows) {
            final String cmd = r[0];
            final String text = r[1];
            src.sendSuccess(() -> Component.literal("  " + cmd).withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(" - " + text).withStyle(ChatFormatting.GRAY)), false);
        }
    }

    /** Shows the traits of other players to whoever ran the command. */
    private static int showOf(CommandSourceStack src, Collection<ServerPlayer> targets) {
        for (ServerPlayer t : targets) {
            List<Trait> traits = get(t);
            final String name = t.getGameProfile().getName();
            if (traits.isEmpty() && active(t).isEmpty()) {
                src.sendSuccess(() -> Component.literal(name + " の体質: なし").withStyle(ChatFormatting.GRAY), false);
                continue;
            }
            src.sendSuccess(() -> Component.literal(name + " の体質:").withStyle(ChatFormatting.GOLD), false);
            for (Component c : categoryLines(t)) src.sendSuccess(() -> c, false);
        }
        return targets.size();
    }

    /** Gives every target exactly {@code count} random traits (0 clears them) and tells the one who ran the command. */
    private static int rerollFor(CommandSourceStack src, Collection<ServerPlayer> targets, int count) {
        for (ServerPlayer t : targets) {
            rollWith(t, count);
        }
        final int n = targets.size();
        final String what = count == 0 ? "体質をすべて消しました" : "体質を" + count + "つ付けました";
        src.sendSuccess(() -> Component.literal(n + "人の" + what).withStyle(ChatFormatting.GOLD), true);
        return n;
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("traits")
                .executes(ctx -> {
                    announce(ctx.getSource().getPlayerOrException(), false);
                    return 1;
                })
                .then(Commands.literal("help")
                        .executes(ctx -> {
                            help(ctx.getSource());
                            return 1;
                        }))
                .then(Commands.literal("reroll").requires(s -> s.hasPermission(2))
                        .executes(ctx -> {
                            roll(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        // /traits reroll 0|1|2  (yourself). Registered before the target form so a bare number is a count.
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, MAX_TRAITS))
                                .executes(ctx -> rerollFor(ctx.getSource(),
                                        List.of(ctx.getSource().getPlayerOrException()),
                                        IntegerArgumentType.getInteger(ctx, "count"))))
                        // /traits reroll @a 1  (targets, then the count)
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("count", IntegerArgumentType.integer(0, MAX_TRAITS))
                                        .executes(ctx -> rerollFor(ctx.getSource(),
                                                EntityArgument.getPlayers(ctx, "targets"),
                                                IntegerArgumentType.getInteger(ctx, "count"))))))
                // /traits @a  (see other players' traits)
                .then(Commands.argument("targets", EntityArgument.players()).requires(s -> s.hasPermission(2))
                        .executes(ctx -> showOf(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))));
    }
}
