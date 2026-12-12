package com.arcane.additions.mobs;

import com.arcane.additions.compat.EpicFightHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Fenrir Cub: a tameable mythical wolf pup. Feed it fish to tame it (about one in three tries). A tamed cub
 * follows you, sits when you right-click it, fights what attacks you and heals with fish.
 * It has no special ability yet. When it dies it does not just vanish: it falls, and its body dissolves into particles
 * of light that rise and scatter.
 */
public class FenrirCub extends TamableAnimal implements GeoEntity {
    private static final RawAnimation BLANK = RawAnimation.begin().thenLoop("blank");
    /** How long the death lasts (ticks): the body falls, glows apart and is gone at the end. */
    private static final int DEATH_TICKS = 40;
    /** From this tick on the body is no longer drawn; only the light is left. */
    private static final int VANISH_AT = 30;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // client side sit blend, so the cub eases down and up
    private float sitBlend, sitBlendO;

    public FenrirCub(EntityType<? extends FenrirCub> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4F));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.0, 10.0F, 2.0F, false));
        this.goalSelector.addGoal(6, new TemptGoal(this, 1.1, Ingredient.of(ItemTags.FISHES), false));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) EpicFightHooks.fenrirBite(this);
        return hit;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ItemTags.FISHES);
    }

    @Override
    public boolean canFallInLove() {
        return false;
    }

    @Override
    public AgeableMob getBreedOffspring(net.minecraft.server.level.ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public void setTame(boolean tame) {
        super.setTame(tame);
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        var damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (tame) {
            if (health != null) health.setBaseValue(30.0);
            if (damage != null) damage.setBaseValue(6.0);
            this.setHealth(30.0F);
        } else {
            if (health != null) health.setBaseValue(20.0);
            if (damage != null) damage.setBaseValue(4.0);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean food = isFood(stack);
        if (this.level().isClientSide) {
            boolean accept = this.isTame() ? (this.isOwnedBy(player) && (!food || this.getHealth() < this.getMaxHealth())) : food;
            return accept ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        if (this.isTame()) {
            if (food && this.getHealth() < this.getMaxHealth()) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                this.heal(6.0F);
                return InteractionResult.SUCCESS;
            }
            if (!food && this.isOwnedBy(player)) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.navigation.stop();
                this.setTarget(null);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (food) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (this.random.nextInt(3) == 0 && !ForgeEventFactory.onAnimalTame(this, player)) {
                this.tame(player);
                this.navigation.stop();
                this.setTarget(null);
                this.setOrderedToSit(true);
                this.level().broadcastEntityEvent(this, (byte) 7);
            } else {
                this.level().broadcastEntityEvent(this, (byte) 6);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) return false;
        this.setOrderedToSit(false);
        return super.hurt(source, amount);
    }

    // ---------------------------------------------------------------- death: dissolving into light

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel sl && !this.isRemoved()) {
            float progress = Mth.clamp(this.deathTime / (float) VANISH_AT, 0F, 1F);
            double w = this.getBbWidth();
            double h = this.getBbHeight();
            // light lifts off the body, more and more of it as the body fades
            int count = 2 + (int) (progress * 6);
            for (int i = 0; i < count; i++) {
                double x = this.getX() + (this.random.nextDouble() - 0.5) * w * 1.4;
                double y = this.getY() + this.random.nextDouble() * h * 0.9 + 0.1;
                double z = this.getZ() + (this.random.nextDouble() - 0.5) * w * 1.4;
                sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.0, 0.0, 0.0, 0.015 + 0.03 * progress);
            }
            if (this.deathTime % 2 == 0) {
                sl.sendParticles(ParticleTypes.GLOW, this.getX(), this.getY() + h * 0.5, this.getZ(),
                        3, w * 0.5, h * 0.4, w * 0.5, 0.05);
            }
            if (this.deathTime == 1) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                        SoundSource.NEUTRAL, 1.2F, 1.5F);
            }
            if (this.deathTime == VANISH_AT) {
                // the body is gone, a last burst of light rises
                this.setInvisible(true);
                sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + h * 0.5, this.getZ(),
                        45, w * 0.6, h * 0.5, w * 0.6, 0.12);
                sl.sendParticles(ParticleTypes.GLOW, this.getX(), this.getY() + h * 0.5, this.getZ(),
                        20, w * 0.5, h * 0.5, w * 0.5, 0.2);
                sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                        SoundSource.NEUTRAL, 1.4F, 1.3F);
            }
            if (this.deathTime >= DEATH_TICKS) {
                this.remove(Entity.RemovalReason.KILLED);
            }
        }
    }

    // ---------------------------------------------------------------- client

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.sitBlendO = this.sitBlend;
            this.sitBlend += ((this.isInSittingPose() ? 1.0F : 0.0F) - this.sitBlend) * 0.18F;
        }
    }

    public float sitBlend(float pt) {
        return Mth.lerp(pt, this.sitBlendO, this.sitBlend);
    }

    // ---------------------------------------------------------------- sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return this.isTame() ? SoundEvents.WOLF_PANT : SoundEvents.WOLF_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.WOLF_STEP, 0.15F, 1.0F);
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            state.getController().setAnimation(BLANK);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
