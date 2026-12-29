package com.arcane.additions.compat.epicfight;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.mobs.BossMob;
import com.arcane.additions.mobs.DragerionBoss;
import com.arcane.additions.mobs.MuscleBoss;
import com.arcane.additions.mobs.PigBobBoss;
import com.arcane.additions.mobs.LabyrinthMinotaur;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.LongHitAnimation;
import yesman.epicfight.api.animation.types.MovementAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.forgeevent.EntityPatchRegistryEvent;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.entity.ai.attribute.EpicFightAttributes;

import java.util.ArrayList;
import java.util.List;

/**
 * Epic Fight support (both sides): the skeleton, the keyframe animations and the entity patch of the Labyrinth Minotaur.
 * The meshes, skeletons and animation files are made by tools/gen_ef.py. The mobs keep their own AI and damage
 * logic; Epic Fight only plays the matching animation whenever they start an attack.
 */
public final class EfCommon {
    public static final Armatures.ArmatureAccessor<Armature> MINOTAUR_ARMATURE =
            Armatures.ArmatureAccessor.create(ArcaneAdditions.MODID, "entity/labyrinth_minotaur", Armature::new);

    public static AnimationAccessor<StaticAnimation> MINO_IDLE, MINO_CHARGE, MINO_WINDUP, MINO_SLAM, MINO_SWEEP,
            MINO_SWEEP_DOUBLE, MINO_ROAR, MINO_STUN;
    public static AnimationAccessor<MovementAnimation> MINO_WALK;
    public static AnimationAccessor<LongHitAnimation> MINO_DEATH;

    public static final Armatures.ArmatureAccessor<Armature> DRAGERION_ARMATURE =
            Armatures.ArmatureAccessor.create(ArcaneAdditions.MODID, "entity/dragerion", Armature::new);
    public static final Armatures.ArmatureAccessor<Armature> PIG_BOB_ARMATURE =
            Armatures.ArmatureAccessor.create(ArcaneAdditions.MODID, "entity/pig_bob", Armature::new);
    public static final Armatures.ArmatureAccessor<Armature> MUSCLE_ARMATURE =
            Armatures.ArmatureAccessor.create(ArcaneAdditions.MODID, "entity/weak_muscle", Armature::new);

    /** The animations of one boss; attacks are in the order of its action numbers, starting at 1. */
    static final class BossAnims {
        AnimationAccessor<StaticAnimation> idle, angryIdle;
        AnimationAccessor<MovementAnimation> walk, angryWalk;
        AnimationAccessor<LongHitAnimation> death;
        final List<AnimationAccessor<StaticAnimation>> attacks = new ArrayList<>();
    }

    private static final BossAnims DRAGERION = new BossAnims();
    private static final BossAnims PIG_BOB = new BossAnims();
    private static final BossAnims MUSCLE = new BossAnims();

    static BossAnims anims(BossMob boss) {
        return boss instanceof DragerionBoss ? DRAGERION : boss instanceof PigBobBoss ? PIG_BOB : MUSCLE;
    }

    private EfCommon() {
    }

    public static void init(IEventBus modBus) {
        AnimationManager.addNoWarningModId(ArcaneAdditions.MODID);
        modBus.addListener(EfCommon::registerAnimations);
        modBus.addListener(EfCommon::registerPatches);
        modBus.addListener(EfCommon::addAttributes);
        modBus.addListener(EfCommon::setup);
    }

    private static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(ArcaneAdditions.MODID, builder -> {
            AssetAccessor<Armature> m = MINOTAUR_ARMATURE;
            MINO_IDLE = builder.nextAccessor("labyrinth_minotaur/idle", a -> new StaticAnimation(true, a, m));
            MINO_WALK = builder.nextAccessor("labyrinth_minotaur/walk", a -> new MovementAnimation(true, a, m));
            MINO_DEATH = builder.nextAccessor("labyrinth_minotaur/death", a -> new LongHitAnimation(0.16F, a, m));
            MINO_WINDUP = builder.nextAccessor("labyrinth_minotaur/charge_windup", a -> new StaticAnimation(0.12F, false, a, m));
            MINO_CHARGE = builder.nextAccessor("labyrinth_minotaur/charge", a -> new StaticAnimation(0.1F, true, a, m));
            MINO_SLAM = builder.nextAccessor("labyrinth_minotaur/slam", a -> new StaticAnimation(0.12F, false, a, m));
            MINO_SWEEP = builder.nextAccessor("labyrinth_minotaur/sweep", a -> new StaticAnimation(0.12F, false, a, m));
            MINO_SWEEP_DOUBLE = builder.nextAccessor("labyrinth_minotaur/sweep_double", a -> new StaticAnimation(0.12F, false, a, m));
            MINO_ROAR = builder.nextAccessor("labyrinth_minotaur/roar", a -> new StaticAnimation(0.12F, false, a, m));
            MINO_STUN = builder.nextAccessor("labyrinth_minotaur/stun", a -> new StaticAnimation(0.08F, false, a, m));

            // same order as the action numbers of each boss
            boss(builder, DRAGERION, "dragerion", DRAGERION_ARMATURE, "bite", "breath", "meteor", "gust", "leap", "nova", "land");
            boss(builder, PIG_BOB, "pig_bob", PIG_BOB_ARMATURE, "slash", "dash", "vortex", "wave", "warp");
            boss(builder, MUSCLE, "weak_muscle", MUSCLE_ARMATURE, "sorry", "flurry", "leap", "clap", "land");
            MUSCLE.angryIdle = builder.nextAccessor("weak_muscle/idle_angry", a -> new StaticAnimation(true, a, MUSCLE_ARMATURE));
            MUSCLE.angryWalk = builder.nextAccessor("weak_muscle/walk_angry", a -> new MovementAnimation(true, a, MUSCLE_ARMATURE));
        });
    }

    private static void boss(AnimationManager.AnimationBuilder builder, BossAnims set, String name,
                             AssetAccessor<Armature> armature, String... attacks) {
        set.idle = builder.nextAccessor(name + "/idle", a -> new StaticAnimation(true, a, armature));
        set.walk = builder.nextAccessor(name + "/walk", a -> new MovementAnimation(true, a, armature));
        set.death = builder.nextAccessor(name + "/death", a -> new LongHitAnimation(0.16F, a, armature));
        set.attacks.clear();
        for (String attack : attacks) {
            set.attacks.add(builder.nextAccessor(name + "/" + attack, a -> new StaticAnimation(0.12F, false, a, armature)));
        }
    }

    private static void registerPatches(EntityPatchRegistryEvent event) {
        event.getTypeEntry().put(AddonEntities.MINOTAUR.get(), entity -> MinotaurPatch::new);
        event.getTypeEntry().put(AddonEntities.DRAGERION.get(), entity -> BossPatch::new);
        event.getTypeEntry().put(AddonEntities.PIG_BOB.get(), entity -> BossPatch::new);
        event.getTypeEntry().put(AddonEntities.MUSCLE.get(), entity -> BossPatch::new);
    }

    private static void addAttributes(EntityAttributeModificationEvent event) {
        addCommon(event, AddonEntities.MINOTAUR.get());
        addCommon(event, AddonEntities.DRAGERION.get());
        addCommon(event, AddonEntities.PIG_BOB.get());
        addCommon(event, AddonEntities.MUSCLE.get());
    }

    private static void addCommon(EntityAttributeModificationEvent event, EntityType<? extends LivingEntity> type) {
        event.add(type, EpicFightAttributes.WEIGHT.get());
        event.add(type, EpicFightAttributes.ARMOR_NEGATION.get());
        event.add(type, EpicFightAttributes.IMPACT.get());
        event.add(type, EpicFightAttributes.MAX_STRIKES.get());
        event.add(type, EpicFightAttributes.STUN_ARMOR.get());
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Armatures.registerEntityTypeArmature(AddonEntities.MINOTAUR.get(), MINOTAUR_ARMATURE);
            Armatures.registerEntityTypeArmature(AddonEntities.DRAGERION.get(), DRAGERION_ARMATURE);
            Armatures.registerEntityTypeArmature(AddonEntities.PIG_BOB.get(), PIG_BOB_ARMATURE);
            Armatures.registerEntityTypeArmature(AddonEntities.MUSCLE.get(), MUSCLE_ARMATURE);
        });
    }

    // ------------------------------------------------------------------------------------------------ playing

    public static void minotaurState(LabyrinthMinotaur boss, int state) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(boss, LivingEntityPatch.class);
        if (patch == null) return;
        AnimationAccessor<StaticAnimation> anim = switch (state) {
            case LabyrinthMinotaur.SLAM -> MINO_SLAM;
            case LabyrinthMinotaur.SWEEP -> boss.isEnraged() ? MINO_SWEEP_DOUBLE : MINO_SWEEP;
            case LabyrinthMinotaur.CHARGE_WINDUP -> MINO_WINDUP;
            case LabyrinthMinotaur.CHARGE -> MINO_CHARGE;
            case LabyrinthMinotaur.ROAR -> MINO_ROAR;
            case LabyrinthMinotaur.STUN -> MINO_STUN;
            default -> null; // back to idle: the living motion takes over by itself
        };
        if (anim != null) patch.playAnimationSynchronized(anim, 0.0F);
    }

    public static void bossAction(BossMob boss, int action) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(boss, LivingEntityPatch.class);
        if (patch == null) return;
        List<AnimationAccessor<StaticAnimation>> attacks = anims(boss).attacks;
        // action 0 is idle: the living motion takes over by itself
        if (action > 0 && action <= attacks.size()) patch.playAnimationSynchronized(attacks.get(action - 1), 0.0F);
    }
}
