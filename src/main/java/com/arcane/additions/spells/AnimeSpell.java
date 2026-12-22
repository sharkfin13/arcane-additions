package com.arcane.additions.spells;

import com.arcane.additions.anime.AnimeHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** The anime style spells. One class, one instance for each kind; the effects are in AnimeHandler. */
@AutoSpellConfig
public class AnimeSpell extends AddonSpell {
    public enum Kind {
        BLAST("blast", SpellRarity.UNCOMMON, SchoolRegistry.FIRE_RESOURCE, 8, 40, 8, 1),
        HALF_HOT_COLD("half_hot_cold", SpellRarity.RARE, SchoolRegistry.ICE_RESOURCE, 6, 45, 8, 1),
        BLACK_WHIP("black_whip", SpellRarity.UNCOMMON, SchoolRegistry.EVOCATION_RESOURCE, 4, 25, 4, 1),
        ZERO_GRAVITY("zero_gravity", SpellRarity.RARE, SchoolRegistry.ENDER_RESOURCE, 4, 40, 6, 1),
        ERASURE("erasure", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 30, 60, 5, 1),
        DECAY("decay", SpellRarity.EPIC, SchoolRegistry.BLOOD_RESOURCE, 30, 70, 3, 1),
        WARP_GATE("warp_gate", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 3, 30, 1, 0),
        PERMEATION("permeation", SpellRarity.RARE, SchoolRegistry.HOLY_RESOURCE, 8, 30, 1, 0),
        REWIND("rewind", SpellRarity.EPIC, SchoolRegistry.HOLY_RESOURCE, 45, 60, 3, 1),
        DOUBLE("double_self", SpellRarity.LEGENDARY, SchoolRegistry.EVOCATION_RESOURCE, 90, 100, 4, 2),
        RAILGUN("railgun", SpellRarity.LEGENDARY, SchoolRegistry.LIGHTNING_RESOURCE, 20, 80, 16, 4),
        SPARK_SPEAR("spark_spear", SpellRarity.UNCOMMON, SchoolRegistry.LIGHTNING_RESOURCE, 5, 30, 6, 1),
        IRON_SAND("iron_sand_sword", SpellRarity.RARE, SchoolRegistry.LIGHTNING_RESOURCE, 40, 50, 6, 1),
        THUNDERFALL("thunderfall", SpellRarity.EPIC, SchoolRegistry.LIGHTNING_RESOURCE, 25, 70, 10, 2),
        EM_RADAR("em_radar", SpellRarity.COMMON, SchoolRegistry.LIGHTNING_RESOURCE, 30, 20, 1, 0),
        BLOOD_MOLD("blood_mold", SpellRarity.EPIC, SchoolRegistry.BLOOD_RESOURCE, 30, 60, 6, 2),
        BLOOD_FIST("blood_fist", SpellRarity.UNCOMMON, SchoolRegistry.BLOOD_RESOURCE, 6, 20, 8, 2),
        BLOOD_ARMOR("blood_armor", SpellRarity.RARE, SchoolRegistry.BLOOD_RESOURCE, 45, 50, 1, 0),
        BLOOD_LANCE("blood_lance", SpellRarity.RARE, SchoolRegistry.BLOOD_RESOURCE, 12, 45, 14, 3),
        FLOWER_SHIELD("flower_shield", SpellRarity.UNCOMMON, SchoolRegistry.BLOOD_RESOURCE, 20, 30, 1, 0),
        CURSE_BLOOD("curse_blood", SpellRarity.EPIC, SchoolRegistry.BLOOD_RESOURCE, 25, 55, 6, 2),
        HATE_LIGHT("hate_light", SpellRarity.LEGENDARY, SchoolRegistry.BLOOD_RESOURCE, 90, 80, 1, 0),
        BLOOD_SLASH("blood_slash", SpellRarity.RARE, SchoolRegistry.BLOOD_RESOURCE, 10, 40, 8, 2);

        final String id;
        final SpellRarity rarity;
        final ResourceLocation school;
        final int cooldown, mana, power, powerPerLevel;

        Kind(String id, SpellRarity rarity, ResourceLocation school, int cooldown, int mana, int power, int powerPerLevel) {
            this.id = id;
            this.rarity = rarity;
            this.school = school;
            this.cooldown = cooldown;
            this.mana = mana;
            this.power = power;
            this.powerPerLevel = powerPerLevel;
        }
    }

    private final Kind kind;

    public AnimeSpell(Kind kind) {
        super(kind.id, kind.rarity, kind.school, 5, kind.cooldown, CastType.INSTANT, 0, kind.mana, 10,
                kind.power, kind.powerPerLevel);
        this.kind = kind;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.arcane_additions." + kind.id + ".effect"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (level.isClientSide || !(entity instanceof ServerPlayer p)) return true;
        String refusal = AnimeHandler.refusal(kind, p, spellLevel);
        if (refusal == null) return true;
        p.displayClientMessage(Component.translatable("ui.arcane_additions.anime." + refusal), true);
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (!level.isClientSide) {
            AnimeHandler.cast(this, kind, caster, spellLevel, getSpellPower(spellLevel, caster));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
