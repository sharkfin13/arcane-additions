package com.arcane.additions.mobs;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/** Which damage counts as magic and which as physical (the same rules the old transformations used). */
final class MobDamage {
    private MobDamage() {
    }

    static boolean isMagic(DamageSource src) {
        try {
            if (src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC) || src.is(DamageTypes.DRAGON_BREATH)) return true;
            // spells of Iron's Spells 'n Spellbooks (and other addons) use their own damage types
            String ns = src.typeHolder().unwrapKey().map(k -> k.location().getNamespace()).orElse("");
            if (ns.equals("irons_spellbooks") || ns.equals("arcane_additions")) return true;
            return src.getClass().getName().contains("ironsspellbooks");
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean isPhysical(DamageSource src) {
        return !src.is(DamageTypeTags.BYPASSES_ARMOR) && !src.is(DamageTypeTags.IS_FIRE) && !src.is(DamageTypeTags.IS_EXPLOSION);
    }
}
