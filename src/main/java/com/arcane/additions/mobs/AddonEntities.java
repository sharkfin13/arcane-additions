package com.arcane.additions.mobs;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registers the mobs of this addon (the Labyrinth Minotaur boss and the Fenrir Cub pet) and their spawn eggs. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class AddonEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ArcaneAdditions.MODID);
    private static final DeferredRegister<Item> EGGS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ArcaneAdditions.MODID);

    public static final RegistryObject<EntityType<LabyrinthMinotaur>> MINOTAUR = ENTITIES.register("labyrinth_minotaur",
            () -> EntityType.Builder.<LabyrinthMinotaur>of(LabyrinthMinotaur::new, MobCategory.MONSTER)
                    .sized(1.7F, 3.0F).clientTrackingRange(10).fireImmune()
                    .build(ArcaneAdditions.MODID + ":labyrinth_minotaur"));

    public static final RegistryObject<EntityType<FenrirCub>> FENRIR_CUB = ENTITIES.register("fenrir_cub",
            () -> EntityType.Builder.<FenrirCub>of(FenrirCub::new, MobCategory.CREATURE)
                    .sized(0.8F, 1.0F).clientTrackingRange(8)
                    .build(ArcaneAdditions.MODID + ":fenrir_cub"));

    public static final RegistryObject<Item> MINOTAUR_EGG = EGGS.register("labyrinth_minotaur_spawn_egg",
            () -> new ForgeSpawnEggItem(MINOTAUR, 0x5C3A28, 0xD9B44A, new Item.Properties()));
    public static final RegistryObject<Item> FENRIR_EGG = EGGS.register("fenrir_cub_spawn_egg",
            () -> new ForgeSpawnEggItem(FENRIR_CUB, 0xE2E8F0, 0x60C4FF, new Item.Properties()));

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        EGGS.register(bus);
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(MINOTAUR.get(), LabyrinthMinotaur.createAttributes().build());
        event.put(FENRIR_CUB.get(), FenrirCub.createAttributes().build());
    }

    @SubscribeEvent
    public static void spawnPlacements(SpawnPlacementRegisterEvent event) {
        // The Minotaur is a very rare natural spawn (see data/.../biome_modifier/labyrinth_minotaur_spawns.json):
        // the usual monster rules (dark enough, solid floor), only one try in six, and never when another
        // Minotaur is within 96 blocks. Spawn eggs and /summon are not affected by this.
        event.register(MINOTAUR.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
                    if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
                        if (random.nextInt(6) != 0) return false;
                        return level.getEntitiesOfClass(LabyrinthMinotaur.class, new AABB(pos).inflate(96)).isEmpty();
                    }
                    return true;
                },
                SpawnPlacementRegisterEvent.Operation.OR);
        event.register(FENRIR_CUB.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    var below = level.getBlockState(pos.below());
                    return below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(Blocks.SNOW_BLOCK)
                            || below.is(Blocks.PODZOL) || below.is(BlockTags.DIRT);
                },
                SpawnPlacementRegisterEvent.Operation.OR);
    }
}
