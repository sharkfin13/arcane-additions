package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import com.arcane.additions.ArcaneAdditions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public class AddonSpells {
    private static final DeferredRegister<AbstractSpell> SPELLS =
            DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, ArcaneAdditions.MODID);

    public static final RegistryObject<AbstractSpell> BORROWED_TIME = SPELLS.register("borrowed_time", BorrowedTimeSpell::new);
    public static final RegistryObject<AbstractSpell> OVERCHARGE = SPELLS.register("overcharge", OverchargeSpell::new);
    public static final RegistryObject<AbstractSpell> RESONANCE_STAKE = SPELLS.register("resonance_stake", ResonanceStakeSpell::new);
    public static final RegistryObject<AbstractSpell> LIFE_SWAP = SPELLS.register("life_swap", LifeSwapSpell::new);
    public static final RegistryObject<AbstractSpell> PRICE_OF_SILENCE = SPELLS.register("price_of_silence", PriceOfSilenceSpell::new);
    public static final RegistryObject<AbstractSpell> MIMIC = SPELLS.register("mimic", MimicSpell::new);
    public static final RegistryObject<AbstractSpell> CHRONO_ANCHOR = SPELLS.register("chrono_anchor", ChronoAnchorSpell::new);
    public static final RegistryObject<AbstractSpell> PLAY_DEAD = SPELLS.register("play_dead", PlayDeadSpell::new);
    public static final RegistryObject<AbstractSpell> SOUNDLESS_VEIL = SPELLS.register("soundless_veil", SoundlessVeilSpell::new);

    public static final RegistryObject<AbstractSpell> SOUNDLESS_CLOAK = SPELLS.register("soundless_cloak", SoundlessCloakSpell::new);
    public static final RegistryObject<AbstractSpell> VENOM_CHALICE = SPELLS.register("venom_chalice", VenomChaliceSpell::new);
    public static final RegistryObject<AbstractSpell> REWRITE = SPELLS.register("rewrite", RewriteSpell::new);
    public static final RegistryObject<AbstractSpell> AMANOJAKU = SPELLS.register("amanojaku", AmanojakuSpell::new);
    public static final RegistryObject<AbstractSpell> TIME_STOP = SPELLS.register("time_stop", TimeStopSpell::new);
    public static final RegistryObject<AbstractSpell> MEMORY_BOOKMARK = SPELLS.register("memory_bookmark", MemoryBookmarkSpell::new);
    public static final RegistryObject<AbstractSpell> TRAIT_EATER = SPELLS.register("trait_eater", TraitEaterSpell::new);
    public static final RegistryObject<AbstractSpell> REPLICATE = SPELLS.register("replicate", ReplicateSpell::new);

    public static final RegistryObject<AbstractSpell> BLAST = anime(AnimeSpell.Kind.BLAST);
    public static final RegistryObject<AbstractSpell> HALF_HOT_COLD = anime(AnimeSpell.Kind.HALF_HOT_COLD);
    public static final RegistryObject<AbstractSpell> BLACK_WHIP = anime(AnimeSpell.Kind.BLACK_WHIP);
    public static final RegistryObject<AbstractSpell> ZERO_GRAVITY = anime(AnimeSpell.Kind.ZERO_GRAVITY);
    public static final RegistryObject<AbstractSpell> ERASURE = anime(AnimeSpell.Kind.ERASURE);
    public static final RegistryObject<AbstractSpell> DECAY = anime(AnimeSpell.Kind.DECAY);
    public static final RegistryObject<AbstractSpell> WARP_GATE = anime(AnimeSpell.Kind.WARP_GATE);
    public static final RegistryObject<AbstractSpell> PERMEATION = anime(AnimeSpell.Kind.PERMEATION);
    public static final RegistryObject<AbstractSpell> REWIND = anime(AnimeSpell.Kind.REWIND);
    public static final RegistryObject<AbstractSpell> DOUBLE = anime(AnimeSpell.Kind.DOUBLE);
    public static final RegistryObject<AbstractSpell> RAILGUN = anime(AnimeSpell.Kind.RAILGUN);
    public static final RegistryObject<AbstractSpell> SPARK_SPEAR = anime(AnimeSpell.Kind.SPARK_SPEAR);
    public static final RegistryObject<AbstractSpell> IRON_SAND = anime(AnimeSpell.Kind.IRON_SAND);
    public static final RegistryObject<AbstractSpell> THUNDERFALL = anime(AnimeSpell.Kind.THUNDERFALL);
    public static final RegistryObject<AbstractSpell> EM_RADAR = anime(AnimeSpell.Kind.EM_RADAR);
    public static final RegistryObject<AbstractSpell> BLOOD_MOLD = anime(AnimeSpell.Kind.BLOOD_MOLD);
    public static final RegistryObject<AbstractSpell> BLOOD_FIST = anime(AnimeSpell.Kind.BLOOD_FIST);
    public static final RegistryObject<AbstractSpell> BLOOD_ARMOR = anime(AnimeSpell.Kind.BLOOD_ARMOR);
    public static final RegistryObject<AbstractSpell> BLOOD_LANCE = anime(AnimeSpell.Kind.BLOOD_LANCE);
    public static final RegistryObject<AbstractSpell> FLOWER_SHIELD = anime(AnimeSpell.Kind.FLOWER_SHIELD);
    public static final RegistryObject<AbstractSpell> CURSE_BLOOD = anime(AnimeSpell.Kind.CURSE_BLOOD);
    public static final RegistryObject<AbstractSpell> HATE_LIGHT = anime(AnimeSpell.Kind.HATE_LIGHT);
    public static final RegistryObject<AbstractSpell> BLOOD_SLASH = anime(AnimeSpell.Kind.BLOOD_SLASH);

    public static final List<RegistryObject<AbstractSpell>> HERO = com.arcane.additions.anime.HeroTable.ALL.stream()
            .<RegistryObject<AbstractSpell>>map(d -> SPELLS.register(d.id(), () -> (AbstractSpell) new HeroSpell(d))).toList();

    private static RegistryObject<AbstractSpell> anime(AnimeSpell.Kind kind) {
        return SPELLS.register(kind.id, () -> new AnimeSpell(kind));
    }

    /** Every spell of this addon, in display order (used for the creative tab). */
    public static List<RegistryObject<AbstractSpell>> all() {
        List<RegistryObject<AbstractSpell>> all = new java.util.ArrayList<>(List.of(BORROWED_TIME, OVERCHARGE, RESONANCE_STAKE, LIFE_SWAP,
                PRICE_OF_SILENCE, MIMIC, CHRONO_ANCHOR, PLAY_DEAD, SOUNDLESS_VEIL, SOUNDLESS_CLOAK, VENOM_CHALICE, REWRITE, AMANOJAKU, TIME_STOP, MEMORY_BOOKMARK, TRAIT_EATER, REPLICATE,
                BLAST, HALF_HOT_COLD, BLACK_WHIP, ZERO_GRAVITY, ERASURE, DECAY, WARP_GATE, PERMEATION, REWIND, DOUBLE,
                RAILGUN, SPARK_SPEAR, IRON_SAND, THUNDERFALL, EM_RADAR,
                BLOOD_MOLD, BLOOD_FIST, BLOOD_ARMOR, BLOOD_LANCE, FLOWER_SHIELD, CURSE_BLOOD, HATE_LIGHT, BLOOD_SLASH));
        all.addAll(HERO);
        return all;
    }

    public static void register(IEventBus bus) {
        SPELLS.register(bus);
    }
}
