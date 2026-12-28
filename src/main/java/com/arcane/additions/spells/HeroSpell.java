package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.anime.HeroDef;
import com.arcane.additions.anime.HeroHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** One of the 200 hero style spells; all of them share this class, the table is in HeroTable. */
@AutoSpellConfig
public class HeroSpell extends AddonSpell {
    private final HeroDef def;

    public HeroSpell(HeroDef d) {
        super(d.id(), d.rarity(), school(d.elem()), 5, d.cooldown(), CastType.INSTANT, 0, mana(d.rarity()),
                Math.max(2, mana(d.rarity()) / 5), power(d.rarity()), d.rarity().ordinal() >= 3 ? 2 : 1);
        this.def = d;
    }

    private static ResourceLocation school(HeroDef.Elem e) {
        return switch (e) {
            case FIRE -> SchoolRegistry.FIRE_RESOURCE;
            case ICE, WATER -> SchoolRegistry.ICE_RESOURCE;
            case ELEC -> SchoolRegistry.LIGHTNING_RESOURCE;
            case LIGHT -> SchoolRegistry.HOLY_RESOURCE;
            case DARK -> SchoolRegistry.ENDER_RESOURCE;
            case BLOOD -> SchoolRegistry.BLOOD_RESOURCE;
            case EARTH, PLANT, POISON -> SchoolRegistry.NATURE_RESOURCE;
            default -> SchoolRegistry.EVOCATION_RESOURCE;
        };
    }

    private static int mana(SpellRarity r) {
        return switch (r) {
            case COMMON -> 15;
            case UNCOMMON -> 25;
            case RARE -> 40;
            case EPIC -> 60;
            default -> 90;
        };
    }

    private static int power(SpellRarity r) {
        return switch (r) {
            case COMMON -> 4;
            case UNCOMMON -> 6;
            case RARE -> 8;
            case EPIC -> 12;
            default -> 16;
        };
    }

    /** Casting motions made by tools/gen_anims.py; the number is the charge time in ticks. */
    private String motion() {
        return switch (def.id()) {
            case "rasengan", "rasengan_barrage", "kieru_rasengan" -> "rasengan_8";
            case "bijuu_rasengan" -> "rasengan_10";
            case "odama_rasengan", "wakusei_rasengan" -> "rasengan_14";
            case "chidori" -> "chidori_16";
            case "raikiri" -> "chidori_12";
            case "rasenshuriken", "sennpo_rasenshuriken" -> "shuriken_14";
            case "choodama_rasenshuriken" -> "shuriken_24";
            case "bijuudama_rasenshuriken" -> "shuriken_30";
            default -> null;
        };
    }

    @Override
    public AnimationHolder getCastFinishAnimation() {
        String m = motion();
        return m == null ? super.getCastFinishAnimation()
                : new AnimationHolder(new ResourceLocation(ArcaneAdditions.MODID, m), true);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("spell.arcane_additions." + def.id() + ".desc"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (level.isClientSide || !(entity instanceof ServerPlayer p)) return true;
        String refusal = HeroHandler.refusal(def, p);
        if (refusal == null) return true;
        p.displayClientMessage(Component.translatable("ui.arcane_additions.anime." + refusal), true);
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (!level.isClientSide) {
            HeroHandler.cast(this, def, caster, spellLevel, getSpellPower(spellLevel, caster));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
