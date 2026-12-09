package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.resources.ResourceLocation;

/** Common base: each spell passes name, school, costs via the constructor. */
public abstract class AddonSpell extends AbstractSpell {
    private final ResourceLocation id;
    private final DefaultConfig config;
    private final CastType castType;

    protected AddonSpell(String name, SpellRarity rarity, ResourceLocation school, int maxLevel, int cooldownSec,
                         CastType castType, int castTime, int baseMana, int manaPerLevel, int basePower, int powerPerLevel) {
        this.id = new ResourceLocation(ArcaneAdditions.MODID, name);
        this.castType = castType;
        this.config = new DefaultConfig()
                .setMinRarity(rarity)
                .setSchoolResource(school)
                .setMaxLevel(maxLevel)
                .setCooldownSeconds(cooldownSec)
                .build();
        this.castTime = castTime;
        this.baseManaCost = baseMana;
        this.manaCostPerLevel = manaPerLevel;
        this.baseSpellPower = basePower;
        this.spellPowerPerLevel = powerPerLevel;
    }

    @Override public ResourceLocation getSpellResource() { return id; }
    @Override public DefaultConfig getDefaultConfig() { return config; }
    @Override public CastType getCastType() { return castType; }
}
