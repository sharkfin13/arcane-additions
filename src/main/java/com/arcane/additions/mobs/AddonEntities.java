package com.arcane.additions.mobs;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.Item;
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

/** Registers the mobs of this addon (the Labyrinth Minotaur boss, the Moss Guardian and the Amethyst Witch) and their spawn eggs. */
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

    public static final RegistryObject<EntityType<MossGuardian>> MOSS_GUARDIAN = ENTITIES.register("moss_guardian",
            () -> EntityType.Builder.<MossGuardian>of(MossGuardian::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.5F).clientTrackingRange(8)
                    .build(ArcaneAdditions.MODID + ":moss_guardian"));

    public static final RegistryObject<EntityType<AmethystWitch>> AMETHYST_WITCH = ENTITIES.register("amethyst_witch",
            () -> EntityType.Builder.<AmethystWitch>of(AmethystWitch::new, MobCategory.MONSTER)
                    .sized(0.5F, 1.45F).clientTrackingRange(8)
                    .build(ArcaneAdditions.MODID + ":amethyst_witch"));

    public static final RegistryObject<Item> MOSS_GUARDIAN_EGG = EGGS.register("moss_guardian_spawn_egg",
            () -> new ForgeSpawnEggItem(MOSS_GUARDIAN, 0x6B7F4A, 0x3A4A2E, new Item.Properties()));

    public static final RegistryObject<Item> AMETHYST_WITCH_EGG = EGGS.register("amethyst_witch_spawn_egg",
            () -> new ForgeSpawnEggItem(AMETHYST_WITCH, 0x6A3FA0, 0xC59BFF, new Item.Properties()));

    public static final RegistryObject<Item> MINOTAUR_EGG = EGGS.register("labyrinth_minotaur_spawn_egg",
            () -> new ForgeSpawnEggItem(MINOTAUR, 0x5C3A28, 0xD9B44A, new Item.Properties()));

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        EGGS.register(bus);
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(MINOTAUR.get(), LabyrinthMinotaur.createAttributes().build());
        event.put(MOSS_GUARDIAN.get(), MossGuardian.createAttributes().build());
        event.put(AMETHYST_WITCH.get(), AmethystWitch.createAttributes().build());
    }

    @SubscribeEvent
    public static void spawnPlacements(SpawnPlacementRegisterEvent event) {
        // The Minotaur is a rare natural spawn on the surface only (see data/.../biome_modifier/labyrinth_minotaur_spawns.json):
        // it needs open sky above it and a solid floor (day or night, so it can be found), only one try in six, and
        // never when another Minotaur is within 96 blocks. Spawn eggs and /summon are not affected by this.
        event.register(MINOTAUR.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
                    if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
                        if (!level.canSeeSky(pos)) return false; // surface only: no caves
                        if (random.nextInt(6) != 0) return false;
                        return level.getEntitiesOfClass(LabyrinthMinotaur.class, new AABB(pos).inflate(96)).isEmpty();
                    }
                    return true;
                },
                SpawnPlacementRegisterEvent.Operation.OR);
        // the Moss Guardian and the Amethyst Witch spawn like ordinary monsters (in the dark, on the ground)
        event.register(MOSS_GUARDIAN.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.OR);
        event.register(AMETHYST_WITCH.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.OR);
    }
}
