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

    public static final RegistryObject<AbstractSpell> SOUL_CHAIN = SPELLS.register("soul_chain", SoulChainSpell::new);
    public static final RegistryObject<AbstractSpell> ECHO_MARK = SPELLS.register("echo_mark", EchoMarkSpell::new);
    public static final RegistryObject<AbstractSpell> BORROWED_TIME = SPELLS.register("borrowed_time", BorrowedTimeSpell::new);
    public static final RegistryObject<AbstractSpell> OVERCHARGE = SPELLS.register("overcharge", OverchargeSpell::new);
    public static final RegistryObject<AbstractSpell> RESONANCE_STAKE = SPELLS.register("resonance_stake", ResonanceStakeSpell::new);
    public static final RegistryObject<AbstractSpell> LIFE_SWAP = SPELLS.register("life_swap", LifeSwapSpell::new);
    public static final RegistryObject<AbstractSpell> MANA_LOAN = SPELLS.register("mana_loan", ManaLoanSpell::new);
    public static final RegistryObject<AbstractSpell> BOND_GUARD = SPELLS.register("bond_guard", BondGuardSpell::new);
    public static final RegistryObject<AbstractSpell> GRUDGE = SPELLS.register("grudge", GrudgeSpell::new);
    public static final RegistryObject<AbstractSpell> PRICE_OF_SILENCE = SPELLS.register("price_of_silence", PriceOfSilenceSpell::new);
    public static final RegistryObject<AbstractSpell> DELAYED_BOMB = SPELLS.register("delayed_bomb", DelayedBombSpell::new);
    public static final RegistryObject<AbstractSpell> MIMIC = SPELLS.register("mimic", MimicSpell::new);

    /** Every spell of this addon, in display order (used for the creative tab). */
    public static List<RegistryObject<AbstractSpell>> all() {
        return List.of(SOUL_CHAIN, ECHO_MARK, BORROWED_TIME, OVERCHARGE, RESONANCE_STAKE, LIFE_SWAP,
                MANA_LOAN, BOND_GUARD, GRUDGE, PRICE_OF_SILENCE, DELAYED_BOMB, MIMIC);
    }

    public static void register(IEventBus bus) {
        SPELLS.register(bus);
    }
}
