package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import com.arcane.additions.ArcaneAdditions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class AddonSpells {
    private static final DeferredRegister<AbstractSpell> SPELLS =
            DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, ArcaneAdditions.MODID);

    public static final RegistryObject<AbstractSpell> THUNDER_SMITE = SPELLS.register("thunder_smite", ThunderSmiteSpell::new);
    public static final RegistryObject<AbstractSpell> FROST_NOVA = SPELLS.register("frost_nova", FrostNovaSpell::new);
    public static final RegistryObject<AbstractSpell> FLAME_WARD = SPELLS.register("flame_ward", FlameWardSpell::new);
    public static final RegistryObject<AbstractSpell> VAMPIRIC_TOUCH = SPELLS.register("vampiric_touch", VampiricTouchSpell::new);
    public static final RegistryObject<AbstractSpell> GRAVITY_WELL = SPELLS.register("gravity_well", GravityWellSpell::new);
    public static final RegistryObject<AbstractSpell> HEALING_PULSE = SPELLS.register("healing_pulse", HealingPulseSpell::new);
    public static final RegistryObject<AbstractSpell> VENOM_BLOOM = SPELLS.register("venom_bloom", VenomBloomSpell::new);

    public static void register(IEventBus bus) {
        SPELLS.register(bus);
    }
}
