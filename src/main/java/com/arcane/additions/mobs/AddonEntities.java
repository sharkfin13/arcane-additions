package com.arcane.additions.mobs;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.anime.DoubleEntity;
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

    public static final RegistryObject<EntityType<DragerionBoss>> DRAGERION = ENTITIES.register("dragerion",
            () -> EntityType.Builder.<DragerionBoss>of(DragerionBoss::new, MobCategory.MONSTER)
                    .sized(5.5F, 8.0F).clientTrackingRange(10).fireImmune()
                    .build(ArcaneAdditions.MODID + ":dragerion"));

    public static final RegistryObject<EntityType<PigBobBoss>> PIG_BOB = ENTITIES.register("pig_bob",
            () -> EntityType.Builder.<PigBobBoss>of(PigBobBoss::new, MobCategory.MONSTER)
                    .sized(1.8F, 4.2F).clientTrackingRange(10).fireImmune()
                    .build(ArcaneAdditions.MODID + ":pig_bob"));

    public static final RegistryObject<EntityType<MuscleBoss>> MUSCLE = ENTITIES.register("weak_muscle",
            () -> EntityType.Builder.<MuscleBoss>of(MuscleBoss::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.3F).clientTrackingRange(10).fireImmune()
                    .build(ArcaneAdditions.MODID + ":weak_muscle"));

    public static final RegistryObject<EntityType<MossGuardian>> MOSS_GUARDIAN = ENTITIES.register("moss_guardian",
            () -> EntityType.Builder.<MossGuardian>of(MossGuardian::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.5F).clientTrackingRange(8)
                    .build(ArcaneAdditions.MODID + ":moss_guardian"));

    public static final RegistryObject<EntityType<AmethystWitch>> AMETHYST_WITCH = ENTITIES.register("amethyst_witch",
            () -> EntityType.Builder.<AmethystWitch>of(AmethystWitch::new, MobCategory.MONSTER)
                    .sized(0.5F, 1.45F).clientTrackingRange(8)
                    .build(ArcaneAdditions.MODID + ":amethyst_witch"));

    public static final RegistryObject<EntityType<DoubleEntity>> DOUBLE = ENTITIES.register("double",
            () -> EntityType.Builder.<DoubleEntity>of(DoubleEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(8).noSave()
                    .build(ArcaneAdditions.MODID + ":double"));

    public static final RegistryObject<EntityType<com.arcane.additions.anime.FxEntity>> FX = ENTITIES.register("fx",
            () -> EntityType.Builder.<com.arcane.additions.anime.FxEntity>of(com.arcane.additions.anime.FxEntity::new, MobCategory.MISC)
                    .sized(0.2F, 0.2F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune()
                    .build(ArcaneAdditions.MODID + ":fx"));

    public static final RegistryObject<Item> MOSS_GUARDIAN_EGG = EGGS.register("moss_guardian_spawn_egg",
            () -> new ForgeSpawnEggItem(MOSS_GUARDIAN, 0x6B7F4A, 0x3A4A2E, new Item.Properties()));

    public static final RegistryObject<Item> AMETHYST_WITCH_EGG = EGGS.register("amethyst_witch_spawn_egg",
            () -> new ForgeSpawnEggItem(AMETHYST_WITCH, 0x6A3FA0, 0xC59BFF, new Item.Properties()));

    public static final RegistryObject<Item> MINOTAUR_EGG = EGGS.register("labyrinth_minotaur_spawn_egg",
            () -> new ForgeSpawnEggItem(MINOTAUR, 0x5C3A28, 0xD9B44A, new Item.Properties()));

    public static final RegistryObject<Item> DRAGERION_EGG = EGGS.register("dragerion_spawn_egg",
            () -> new ForgeSpawnEggItem(DRAGERION, 0x3A2230, 0xC35CFF, new Item.Properties()));

    public static final RegistryObject<Item> PIG_BOB_EGG = EGGS.register("pig_bob_spawn_egg",
            () -> new ForgeSpawnEggItem(PIG_BOB, 0xE8A48C, 0xEABA3E, new Item.Properties()));

    public static final RegistryObject<Item> MUSCLE_EGG = EGGS.register("weak_muscle_spawn_egg",
            () -> new ForgeSpawnEggItem(MUSCLE, 0xC08864, 0x708454, new Item.Properties()));

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        EGGS.register(bus);
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(DOUBLE.get(), DoubleEntity.createAttributes().build());
        event.put(MINOTAUR.get(), LabyrinthMinotaur.createAttributes().build());
        event.put(MOSS_GUARDIAN.get(), MossGuardian.createAttributes().build());
        event.put(DRAGERION.get(), DragerionBoss.createAttributes().build());
        event.put(PIG_BOB.get(), PigBobBoss.createAttributes().build());
        event.put(MUSCLE.get(), MuscleBoss.createAttributes().build());
        event.put(AMETHYST_WITCH.get(), AmethystWitch.createAttributesWithMagic().build());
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
        // the three big bosses are very rare: the Nether, the End and the deep dark (see the biome modifiers)
        boss(event, DRAGERION.get(), DragerionBoss.class, 10);
        boss(event, PIG_BOB.get(), PigBobBoss.class, 40);
        boss(event, MUSCLE.get(), MuscleBoss.class, 60);
        // the Moss Guardian and the Amethyst Witch: ordinary monster rules (dark enough), but on the surface only
        // (open sky above, so never in caves); natural spawns only. Spawn eggs and /summon are not affected.
        event.register(MOSS_GUARDIAN.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AddonEntities::surfaceMonster, SpawnPlacementRegisterEvent.Operation.OR);
        event.register(AMETHYST_WITCH.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AddonEntities::surfaceMonster, SpawnPlacementRegisterEvent.Operation.OR);
    }

    /** One natural try in oneIn, and never with another of the same boss within 192 blocks. */
    private static <T extends BossMob> void boss(SpawnPlacementRegisterEvent event, EntityType<T> boss, Class<T> kind, int oneIn) {
        event.register(boss, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    if (!net.minecraft.world.entity.monster.Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
                        return false;
                    }
                    if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
                        if (random.nextInt(oneIn) != 0) return false;
                        return level.getEntitiesOfClass(kind, new AABB(pos).inflate(192)).isEmpty();
                    }
                    return true;
                },
                SpawnPlacementRegisterEvent.Operation.OR);
    }

    private static boolean surfaceMonster(EntityType<? extends Mob> type, net.minecraft.world.level.ServerLevelAccessor level,
                                          MobSpawnType reason, net.minecraft.core.BlockPos pos,
                                          net.minecraft.util.RandomSource random) {
        if (!net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules(
                (EntityType<? extends net.minecraft.world.entity.monster.Monster>) type, level, reason, pos, random)) {
            return false;
        }
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            return level.canSeeSky(pos);
        }
        return true;
    }

    /**
     * Very rarely (one natural Moss Guardian or Amethyst Witch spawn in twenty) the three come together: the Golem, the
     * Sorceress and the Labyrinth Minotaur, one of each. Called from finalizeSpawn of the Golem and the Sorceress; the
     * other two are spawned with another spawn type, so they never start another pack. No pack when a Minotaur is
     * already within 96 blocks (there is only ever one around).
     */
    public static void maybePack(Mob first, net.minecraft.world.level.ServerLevelAccessor level, MobSpawnType reason) {
        if (reason != MobSpawnType.NATURAL || first.getRandom().nextInt(20) != 0) return;
        if (!level.getEntitiesOfClass(LabyrinthMinotaur.class, new AABB(first.blockPosition()).inflate(96)).isEmpty()) return;
        java.util.List<EntityType<? extends Mob>> kinds = java.util.List.of(MINOTAUR.get(), MOSS_GUARDIAN.get(), AMETHYST_WITCH.get());
        for (EntityType<? extends Mob> kind : kinds) {
            if (kind == first.getType()) continue;
            for (int attempt = 0; attempt < 6; attempt++) {
                double a = first.getRandom().nextDouble() * Math.PI * 2.0;
                double r = 3.5 + first.getRandom().nextDouble() * 3.5;
                net.minecraft.core.BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        net.minecraft.core.BlockPos.containing(first.getX() + Math.cos(a) * r, first.getY(), first.getZ() + Math.sin(a) * r));
                if (Math.abs(top.getY() - first.getY()) > 4 || !level.canSeeSky(top)) continue;
                Mob extra = kind.create(level.getLevel());
                if (extra == null) break;
                extra.moveTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, first.getRandom().nextFloat() * 360F, 0F);
                if (!level.noCollision(extra)) continue;
                extra.finalizeSpawn(level, level.getCurrentDifficultyAt(top), MobSpawnType.EVENT, null, null);
                level.addFreshEntityWithPassengers(extra);
                break;
            }
        }
    }
}
