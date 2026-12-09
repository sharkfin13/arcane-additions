package com.arcane.additions.spells;

import com.arcane.additions.ArcaneHandler;
import com.arcane.additions.StakeStandHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Resonance Stake: plants a scarecrow. The next spell you cast near it is copied by the scarecrow,
 * which casts the very same spell from its position at the closest enemy, then vanishes.
 */
@AutoSpellConfig
public class ResonanceStakeSpell extends AddonSpell {
    private static final int DURATION_TICKS = 400;

    public ResonanceStakeSpell() {
        super("resonance_stake", SpellRarity.RARE, SchoolRegistry.EVOCATION_RESOURCE, 5, 40,
                CastType.INSTANT, 0, 40, 8, 5, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1)),
                Component.translatable("ui.arcane_additions.stake_charges", 1));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        var hit = Utils.getTargetBlock(level, caster, ClipContext.Fluid.NONE, 20);
        // Nudge the spot slightly away from the surface that was hit.
        Vec3 pos = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.3));
        var t = caster.getPersistentData();
        long now = level.getGameTime();

        if (level instanceof ServerLevel sl) {
            // Replace a previous scarecrow of this caster.
            if (t.contains(StakeStandHandler.STAND_KEY)) {
                StakeStandHandler.remove(sl, t);
            }
            ArmorStand stand = new ArmorStand(sl, pos.x, pos.y, pos.z);
            stand.setNoGravity(true);
            stand.setInvulnerable(true);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
            stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
            // Arms spread wide, like a scarecrow.
            stand.setLeftArmPose(new Rotations(0f, 0f, -90f));
            stand.setRightArmPose(new Rotations(0f, 0f, 90f));
            stand.setYRot(caster.getYRot() + 180f);
            // Marker: no hitbox, and no one can take its items.
            CompoundTag tag = new CompoundTag();
            stand.saveWithoutId(tag);
            tag.putBoolean("Marker", true);
            tag.putInt("DisabledSlots", 4144959);
            stand.load(tag);
            stand.getPersistentData().putLong(StakeStandHandler.STAND_END, now + DURATION_TICKS + 20);
            sl.addFreshEntity(stand);
            t.putString(StakeStandHandler.STAND_KEY, stand.getUUID().toString());
            sl.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.0, pos.z, 20, 0.3, 0.6, 0.3, 0.05);
            sl.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.2, pos.z, 10, 0.3, 0.1, 0.3, 0.02);
        }

        t.putLong(ArcaneHandler.STAKE_END, now + DURATION_TICKS);
        t.putInt(ArcaneHandler.STAKE_CHARGES, 1);
        t.putFloat(ArcaneHandler.STAKE_POWER, getSpellPower(spellLevel, caster) / 5f);
        t.putDouble(ArcaneHandler.STAKE_X, pos.x);
        t.putDouble(ArcaneHandler.STAKE_Y, pos.y);
        t.putDouble(ArcaneHandler.STAKE_Z, pos.z);
        t.putString(ArcaneHandler.STAKE_DIM, level.dimension().location().toString());
        super.onCast(level, spellLevel, caster, source, data);
    }
}
