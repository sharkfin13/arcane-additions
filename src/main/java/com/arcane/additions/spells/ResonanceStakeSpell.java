package com.arcane.additions.spells;

import com.arcane.additions.ArcaneHandler;
import com.arcane.additions.StakeStandHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
            // Replace a previous scarecrow of this caster (uses the old position stored in the caster's data).
            if (t.contains(StakeStandHandler.STAND_KEY)) {
                StakeStandHandler.remove(sl, caster);
            }
            buildScarecrow(sl, pos, caster, now);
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

    /** Builds a scarecrow out of block display entities: a pole, a hay body, hay arms and a pumpkin head. */
    private void buildScarecrow(ServerLevel sl, Vec3 pos, LivingEntity caster, long now) {
        String tag = "aa_scarecrow_" + caster.getUUID();
        caster.getPersistentData().putString(StakeStandHandler.STAND_KEY, tag);
        long end = now + DURATION_TICKS + 20;

        // The pumpkin face looks toward the caster.
        Direction face = Direction.getNearest(caster.getX() - pos.x, 0, caster.getZ() - pos.z);
        if (face.getAxis() == Direction.Axis.Y) face = Direction.SOUTH;

        // pole
        part(sl, pos, tag, end, "minecraft:oak_log", null, -0.1f, 0f, -0.1f, 0.2f, 1.5f, 0.2f);
        // body
        part(sl, pos, tag, end, "minecraft:hay_block", null, -0.25f, 0.55f, -0.17f, 0.5f, 0.6f, 0.34f);
        // arms spread wide
        part(sl, pos, tag, end, "minecraft:hay_block", null, -0.8f, 0.95f, -0.12f, 1.6f, 0.22f, 0.24f);
        // head
        part(sl, pos, tag, end, "minecraft:carved_pumpkin", face.getName(), -0.22f, 1.15f, -0.22f, 0.44f, 0.44f, 0.44f);
        // hat
        part(sl, pos, tag, end, "minecraft:dark_oak_planks", null, -0.3f, 1.57f, -0.3f, 0.6f, 0.06f, 0.6f);
        part(sl, pos, tag, end, "minecraft:dark_oak_planks", null, -0.17f, 1.6f, -0.17f, 0.34f, 0.3f, 0.34f);
    }

    private void part(ServerLevel sl, Vec3 pos, String tag, long end, String block, String facing,
                      float tx, float ty, float tz, float sx, float sy, float sz) {
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(sl);
        if (d == null) return;
        CompoundTag nbt = new CompoundTag();
        d.saveWithoutId(nbt);
        CompoundTag state = new CompoundTag();
        state.put("Name", StringTag.valueOf(block));
        if (facing != null) {
            CompoundTag props = new CompoundTag();
            props.putString("facing", facing);
            state.put("Properties", props);
        }
        nbt.put("block_state", state);
        CompoundTag tr = new CompoundTag();
        tr.put("translation", floats(tx, ty, tz));
        tr.put("left_rotation", floats(0f, 0f, 0f, 1f));
        tr.put("scale", floats(sx, sy, sz));
        tr.put("right_rotation", floats(0f, 0f, 0f, 1f));
        nbt.put("transformation", tr);
        d.load(nbt);
        d.setPos(pos.x, pos.y, pos.z);
        d.addTag(tag);
        d.getPersistentData().putLong(StakeStandHandler.STAND_END, end);
        sl.addFreshEntity(d);
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }
}
