package com.arcane.additions.compat.epicfight;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.mobs.FenrirCub;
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

/**
 * Epic Fight support (both sides): the skeletons, the keyframe animations and the entity patches of the two mobs.
 * The meshes, skeletons and animation files are made by tools/gen_ef.py. The mobs keep their own AI and damage
 * logic; Epic Fight only plays the matching animation whenever they start an attack.
 */
public final class EfCommon {
    public static final Armatures.ArmatureAccessor<Armature> MINOTAUR_ARMATURE =
            Armatures.ArmatureAccessor.create(ArcaneAdditions.MODID, "entity/labyrinth_minotaur", Armature::new);
    public static final Armatures.ArmatureAccessor<Armature> FENRIR_ARMATURE =
            Armatures.ArmatureAccessor.create(ArcaneAdditions.MODID, "entity/fenrir_cub", Armature::new);

    public static AnimationAccessor<StaticAnimation> MINO_IDLE, MINO_CHARGE, MINO_WINDUP, MINO_SLAM, MINO_SWEEP,
            MINO_SWEEP_DOUBLE, MINO_ROAR, MINO_STUN;
    public static AnimationAccessor<MovementAnimation> MINO_WALK;
    public static AnimationAccessor<LongHitAnimation> MINO_DEATH;
    public static AnimationAccessor<StaticAnimation> FEN_IDLE, FEN_SIT, FEN_BITE;
    public static AnimationAccessor<MovementAnimation> FEN_WALK, FEN_RUN;
    public static AnimationAccessor<LongHitAnimation> FEN_DEATH;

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

            AssetAccessor<Armature> f = FENRIR_ARMATURE;
            FEN_IDLE = builder.nextAccessor("fenrir_cub/idle", a -> new StaticAnimation(true, a, f));
            FEN_WALK = builder.nextAccessor("fenrir_cub/walk", a -> new MovementAnimation(true, a, f));
            FEN_RUN = builder.nextAccessor("fenrir_cub/run", a -> new MovementAnimation(true, a, f));
            FEN_SIT = builder.nextAccessor("fenrir_cub/sit", a -> new StaticAnimation(0.3F, true, a, f));
            FEN_BITE = builder.nextAccessor("fenrir_cub/bite", a -> new StaticAnimation(0.06F, false, a, f));
            FEN_DEATH = builder.nextAccessor("fenrir_cub/death", a -> new LongHitAnimation(0.16F, a, f));
        });
    }

    private static void registerPatches(EntityPatchRegistryEvent event) {
        event.getTypeEntry().put(AddonEntities.MINOTAUR.get(), entity -> MinotaurPatch::new);
        event.getTypeEntry().put(AddonEntities.FENRIR_CUB.get(), entity -> FenrirPatch::new);
    }

    private static void addAttributes(EntityAttributeModificationEvent event) {
        addCommon(event, AddonEntities.MINOTAUR.get());
        addCommon(event, AddonEntities.FENRIR_CUB.get());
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
            Armatures.registerEntityTypeArmature(AddonEntities.FENRIR_CUB.get(), FENRIR_ARMATURE);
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

    public static void fenrirBite(FenrirCub cub) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(cub, LivingEntityPatch.class);
        if (patch != null && !cub.isInSittingPose()) patch.playAnimationSynchronized(FEN_BITE, 0.0F);
    }
}
