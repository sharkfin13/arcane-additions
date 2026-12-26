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
    public static final RegistryObject<AbstractSpell> TIME_WAGER = SPELLS.register("time_wager", TimeWagerSpell::new);

    /** Every spell of this addon, in display order (used for the creative tab). */
    public static List<RegistryObject<AbstractSpell>> all() {
        return List.of(BORROWED_TIME, OVERCHARGE, RESONANCE_STAKE, LIFE_SWAP,
                PRICE_OF_SILENCE, MIMIC, CHRONO_ANCHOR, PLAY_DEAD, SOUNDLESS_VEIL, SOUNDLESS_CLOAK, VENOM_CHALICE, REWRITE, AMANOJAKU, TIME_STOP, MEMORY_BOOKMARK, TRAIT_EATER, REPLICATE, TIME_WAGER);
    }

    public static void register(IEventBus bus) {
        SPELLS.register(bus);
    }
}
