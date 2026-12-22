package com.arcane.additions.anime;

import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector3f;

/** One hero style spell: its id, rarity, cooldown (seconds) and the list of steps it does (see HeroHandler). */
public record HeroDef(String id, SpellRarity rarity, int cooldown, String ops) {
    public enum Elem {
        FIRE(ParticleTypes.FLAME, SoundEvents.BLAZE_SHOOT),
        ICE(ParticleTypes.SNOWFLAKE, SoundEvents.GLASS_BREAK),
        ELEC(ParticleTypes.ELECTRIC_SPARK, SoundEvents.TRIDENT_THUNDER),
        WIND(ParticleTypes.CLOUD, SoundEvents.PHANTOM_FLAP),
        EARTH(ParticleTypes.ASH, SoundEvents.GRAVEL_BREAK),
        WATER(ParticleTypes.SPLASH, SoundEvents.GENERIC_SPLASH),
        DARK(ParticleTypes.SMOKE, SoundEvents.WITHER_SHOOT),
        LIGHT(ParticleTypes.END_ROD, SoundEvents.BEACON_POWER_SELECT),
        BLOOD(new DustParticleOptions(new Vector3f(0.75F, 0.03F, 0.06F), 1.3F), SoundEvents.HONEY_BLOCK_SLIDE),
        POISON(new DustParticleOptions(new Vector3f(0.35F, 0.8F, 0.2F), 1.3F), SoundEvents.SLIME_SQUISH),
        SONIC(ParticleTypes.NOTE, SoundEvents.EVOKER_CAST_SPELL),
        PLANT(ParticleTypes.COMPOSTER, SoundEvents.GRASS_BREAK),
        MAGIC(ParticleTypes.WITCH, SoundEvents.ENCHANTMENT_TABLE_USE),
        BODY(ParticleTypes.CRIT, SoundEvents.PLAYER_ATTACK_STRONG);

        public final ParticleOptions particle;
        public final SoundEvent sound;

        Elem(ParticleOptions particle, SoundEvent sound) {
            this.particle = particle;
            this.sound = sound;
        }
    }

    /** The element named by the first "particle:" step. */
    public Elem elem() {
        for (String s : ops.split(";")) {
            if (s.startsWith("particle:")) return Elem.valueOf(s.substring(9));
        }
        return Elem.BODY;
    }
}
