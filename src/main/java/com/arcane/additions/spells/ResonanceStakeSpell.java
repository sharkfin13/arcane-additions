package com.arcane.additions.spells;

import com.arcane.additions.StakeStandHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.core.BlockPos;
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
 * Resonance Scarecrow: plants scarecrows. The next spell you cast near them is copied by every scarecrow in range:
 * each one casts the very same spell from its position at the closest enemy, then vanishes.
 * The rarity of the spell level sets how long they stay and how many there are:
 * rarity Rare = 20 s and 1, Epic = 30 s and 2, Legendary = 40 s and 3 (Common and Uncommon count as Rare).
 * From Epic up, a scarecrow with no enemy near it fires at the spot the caster is looking at instead.
 */
@AutoSpellConfig
public class ResonanceStakeSpell extends AddonSpell {

    public ResonanceStakeSpell() {
        super("resonance_stake", SpellRarity.RARE, SchoolRegistry.EVOCATION_RESOURCE, 5, 40,
                CastType.INSTANT, 0, 40, 8, 5, 1);
    }

    /** SpellRarity order is Common(0), Uncommon(1), Rare(2), Epic(3), Legendary(4); lower ones count as Rare. */
    private int rank(int spellLevel) {
        return Math.max(2, getRarity(spellLevel).ordinal());
    }

    private int durationTicks(int spellLevel) {
        return 200 * rank(spellLevel);
    }

    private int scarecrowCount(int spellLevel) {
        return rank(spellLevel) - 1;
    }

    /** Epic or higher: with no enemy around, the scarecrows fire at the caster's look point. */
    private boolean mayAim(int spellLevel) {
        return rank(spellLevel) >= 3;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.scarecrow_count", scarecrowCount(spellLevel)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        var hit = Utils.getTargetBlock(level, caster, ClipContext.Fluid.NONE, 20);
        // Nudge the spot slightly away from the surface that was hit.
        Vec3 center = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.3));
        var t = caster.getPersistentData();
        long now = level.getGameTime();
        int count = scarecrowCount(spellLevel);
        int duration = durationTicks(spellLevel);

        if (level instanceof ServerLevel sl) {
            // Replace the previous scarecrows of this caster.
            if (t.contains(StakeStandHandler.LIST_KEY)) {
                StakeStandHandler.clear(sl, caster);
            }
            String base = "aa_scarecrow_" + caster.getUUID();
            ListTag list = new ListTag();
            for (int i = 0; i < count; i++) {
                Vec3 pos = center;
                if (i > 0) {
                    // The others stand in a ring around the first one.
                    double angle = Math.PI * 2 * (i - 1) / Math.max(1, count - 1);
                    pos = groundAt(sl, center.x + Math.cos(angle) * 2.5, center.y, center.z + Math.sin(angle) * 2.5);
                }
                buildScarecrow(sl, pos, caster, StakeStandHandler.partTag(base, i), base, now + duration + 20);
                CompoundTag entry = new CompoundTag();
                entry.putInt("i", i);
                entry.putDouble("x", pos.x);
                entry.putDouble("y", pos.y);
                entry.putDouble("z", pos.z);
                list.add(entry);
                sl.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.0, pos.z, 20, 0.3, 0.6, 0.3, 0.05);
                sl.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.2, pos.z, 10, 0.3, 0.1, 0.3, 0.02);
            }
            t.putString(StakeStandHandler.STAND_KEY, base);
            t.put(StakeStandHandler.LIST_KEY, list);
            t.putLong(StakeStandHandler.END_KEY, now + duration);
            t.putString(StakeStandHandler.DIM_KEY, level.dimension().location().toString());
            t.putBoolean(StakeStandHandler.AIM_KEY, mayAim(spellLevel));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    /** Finds the ground near the given height: the top of the first solid block going down (up to 4 blocks). */
    private static Vec3 groundAt(ServerLevel sl, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y + 1, z);
        for (int i = 0; i < 6; i++) {
            if (!sl.getBlockState(pos).isAir() && sl.getBlockState(pos.above()).isAir()) {
                return new Vec3(x, pos.getY() + 1.0, z);
            }
            pos = pos.below();
        }
        return new Vec3(x, y, z);
    }

    /** Builds a scarecrow out of block display entities: a pole, a hay body, hay arms and a pumpkin head. */
    private void buildScarecrow(ServerLevel sl, Vec3 pos, LivingEntity caster, String tag, String baseTag, long end) {
        // The pumpkin face looks toward the caster.
        Direction face = Direction.getNearest(caster.getX() - pos.x, 0, caster.getZ() - pos.z);
        if (face.getAxis() == Direction.Axis.Y) face = Direction.SOUTH;

        // pole
        part(sl, pos, tag, baseTag, end, "minecraft:oak_log", null, -0.1f, 0f, -0.1f, 0.2f, 1.5f, 0.2f);
        // body
        part(sl, pos, tag, baseTag, end, "minecraft:hay_block", null, -0.25f, 0.55f, -0.17f, 0.5f, 0.6f, 0.34f);
        // arms spread wide
        part(sl, pos, tag, baseTag, end, "minecraft:hay_block", null, -0.8f, 0.95f, -0.12f, 1.6f, 0.22f, 0.24f);
        // head
        part(sl, pos, tag, baseTag, end, "minecraft:carved_pumpkin", face.getName(), -0.22f, 1.15f, -0.22f, 0.44f, 0.44f, 0.44f);
        // hat
        part(sl, pos, tag, baseTag, end, "minecraft:dark_oak_planks", null, -0.3f, 1.57f, -0.3f, 0.6f, 0.06f, 0.6f);
        part(sl, pos, tag, baseTag, end, "minecraft:dark_oak_planks", null, -0.17f, 1.6f, -0.17f, 0.34f, 0.3f, 0.34f);
    }

    private void part(ServerLevel sl, Vec3 pos, String tag, String baseTag, long end, String block, String facing,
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
        d.addTag(baseTag);
        d.getPersistentData().putLong(StakeStandHandler.STAND_END, end);
        sl.addFreshEntity(d);
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }
}
