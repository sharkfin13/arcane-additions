package com.arcane.additions.anime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** Walls and pillars made by spells. They are saved with the world, so they also go away after a restart. */
public class TempBlocks extends SavedData {
    private record Entry(long end, String block) {}

    private final Map<BlockPos, Entry> blocks = new HashMap<>();

    public static TempBlocks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TempBlocks::load, TempBlocks::new, "arcane_additions_temp_blocks");
    }

    private static TempBlocks load(CompoundTag tag) {
        TempBlocks d = new TempBlocks();
        ListTag list = tag.getList("blocks", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            d.blocks.put(BlockPos.of(t.getLong("pos")), new Entry(t.getLong("end"), t.getString("block")));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        blocks.forEach((pos, e) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putLong("end", e.end());
            t.putString("block", e.block());
            list.add(t);
        });
        tag.put("blocks", list);
        return tag;
    }

    public void place(ServerLevel level, BlockPos pos, Block block, long end) {
        if (!level.getBlockState(pos).canBeReplaced()) return;
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(pos)).isEmpty()) return;
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        blocks.put(pos.immutable(), new Entry(end, BuiltInRegistries.BLOCK.getKey(block).toString()));
        setDirty();
    }

    public void tick(ServerLevel level) {
        if (blocks.isEmpty()) return;
        long now = level.getGameTime();
        blocks.entrySet().removeIf(en -> {
            if (en.getValue().end() > now || !level.isLoaded(en.getKey())) return false;
            Block b = BuiltInRegistries.BLOCK.get(new ResourceLocation(en.getValue().block()));
            if (level.getBlockState(en.getKey()).is(b)) level.removeBlock(en.getKey(), false);
            setDirty();
            return true;
        });
    }

    /** Breaking such a block gives nothing. */
    public boolean take(BlockPos pos) {
        if (blocks.remove(pos) == null) return false;
        setDirty();
        return true;
    }
}
