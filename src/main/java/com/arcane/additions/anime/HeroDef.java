package com.arcane.additions.anime;

import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

/** One hero style spell: what it does (type), what it is made of (element) and how rare it is. */
public record HeroDef(String id, Type type, Elem elem, SpellRarity rarity) {
    public enum Type { BOLT, BURST, CONE, SELF_BUFF, AURA, DASH, PULL, DEBUFF, HEAL, BARRIER, BLINK, DRAIN }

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

        /** What an enemy suffers when this element hits it. */
        public void debuff(LivingEntity t, LivingEntity caster, int level) {
            int ticks = (3 + level) * 20;
            switch (this) {
                case FIRE -> t.setSecondsOnFire(3 + level);
                case ICE -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2), caster);
                case ELEC -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 4), caster);
                case EARTH -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1), caster);
                case WATER, SONIC -> t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, ticks, 0), caster);
                case DARK -> t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0), caster);
                case LIGHT -> t.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks * 2, 0), caster);
                case BLOOD, MAGIC -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0), caster);
                case POISON -> t.addEffect(new MobEffectInstance(MobEffects.POISON, ticks, 1), caster);
                case PLANT -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4), caster);
                default -> { }
            }
        }

        /** What the caster gets from a self buff of this element. */
        public void buff(LivingEntity c, int ticks) {
            switch (this) {
                case FIRE, BODY -> c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 1));
                case ICE -> c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1));
                case ELEC -> c.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 2));
                case WIND, SONIC -> {
                    c.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1));
                    c.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks, 1));
                }
                case EARTH -> {
                    c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1));
                    c.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, 1));
                }
                case WATER, PLANT -> c.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 1));
                case DARK, POISON -> {
                    c.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks, 0));
                    c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0));
                }
                case LIGHT, BLOOD -> {
                    c.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 0));
                    c.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0));
                }
                case MAGIC -> {
                    c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0));
                    c.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0));
                    c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0));
                }
            }
        }
    }
}
