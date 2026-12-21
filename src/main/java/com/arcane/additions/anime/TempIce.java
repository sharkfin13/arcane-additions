package com.arcane.additions.anime;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** The ice walls. Saved with the world, so a wall still goes away after the server was stopped. */
public class TempIce extends SavedData {
    private final Map<BlockPos, Long> ice = new HashMap<>();

    public static TempIce get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TempIce::load, TempIce::new, "arcane_additions_ice");
    }

    private static TempIce load(CompoundTag tag) {
        TempIce d = new TempIce();
        ListTag list = tag.getList("ice", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            d.ice.put(BlockPos.of(t.getLong("pos")), t.getLong("end"));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        ice.forEach((pos, end) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putLong("end", end);
            list.add(t);
        });
        tag.put("ice", list);
        return tag;
    }

    public void place(ServerLevel level, BlockPos pos, long end) {
        if (!level.getBlockState(pos).isAir()) return;
        level.setBlockAndUpdate(pos, Blocks.PACKED_ICE.defaultBlockState());
        ice.put(pos.immutable(), end);
        setDirty();
    }

    public void tick(ServerLevel level) {
        if (ice.isEmpty()) return;
        long now = level.getGameTime();
        ice.entrySet().removeIf(e -> {
            if (e.getValue() > now || !level.isLoaded(e.getKey())) return false;
            if (level.getBlockState(e.getKey()).is(Blocks.PACKED_ICE)) level.removeBlock(e.getKey(), false);
            setDirty();
            return true;
        });
    }

    /** Breaking a wall block gives nothing. */
    public boolean take(BlockPos pos) {
        if (ice.remove(pos) == null) return false;
        setDirty();
        return true;
    }
}
