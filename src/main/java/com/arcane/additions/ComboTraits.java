package com.arcane.additions;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Data-driven traits: about a thousand "when X, Y" passives read from combo_traits.json.
 * Every trait is a trigger (when it is active) plus an effect (what it does), with an optional drawback.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ComboTraits {

    public static final class Def {
        public String id, name, desc, trig, eff;
        public int p, tw;
        public float val() { return p / 100f; }
    }

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final String KEY_COMBOS = "aa_combos";
    private static Map<String, Def> DEFS;

    public static synchronized Map<String, Def> defs() {
        if (DEFS != null) return DEFS;
        Map<String, Def> m = new LinkedHashMap<>();
        try (InputStream in = ComboTraits.class.getResourceAsStream("/combo_traits.json")) {
            if (in != null) {
                JsonArray arr = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonArray.class);
                for (JsonElement el : arr) {
                    JsonObject o = el.getAsJsonObject();
                    Def d = new Def();
                    d.id = o.get("id").getAsString();
                    d.name = o.get("name").getAsString();
                    d.desc = o.get("desc").getAsString();
                    d.trig = o.get("trig").getAsString();
                    d.eff = o.get("eff").getAsString();
                    d.p = o.has("p") ? o.get("p").getAsInt() : 0;
                    d.tw = o.has("tw") ? o.get("tw").getAsInt() : -1;
                    m.put(d.id, d);
                }
            }
        } catch (Exception ex) {
            LOGGER.error("combo_traits.json could not be read", ex);
        }
        DEFS = m;
        return m;
    }

    // ---- storage (kept with the other persisted trait data) ----

    public static List<Def> get(Player p) {
        List<Def> out = new ArrayList<>();
        String s = Trait.persisted(p).getString(KEY_COMBOS);
        if (s.isEmpty()) return out;
        Map<String, Def> m = defs();
        for (String id : s.split(",")) {
            Def d = m.get(id);
            if (d != null) out.add(d);
        }
        return out;
    }

    public static void set(Player p, List<Def> list) {
        StringBuilder sb = new StringBuilder();
        for (Def d : list) {
            if (sb.length() > 0) sb.append(',');
            sb.append(d.id);
        }
        Trait.persisted(p).putString(KEY_COMBOS, sb.toString());
        STATES.remove(p.getUUID());
    }

    // ---- per-player runtime state ----

    private static final class Slot {
        boolean on;
        long since;
        long lockUntil;
    }

    private static final class State {
        final Map<String, Slot> slots = new HashMap<>();
        long spawn, lastHurt = -9999, lastHeal = -9999, lastEat = -9999, lastJump = -9999, lastKill = -9999;
        long lastFirst = -9999, lastBack = -9999, lastSpell = -9999, lastRepeat = -9999, lastVariety = -9999, lastLong = -9999;
        long lastLevelUp = -9999, lastRecast = -9999, lastGrace = -9999;
        String lastSpellId = "";
        Object lastSchool = null;
        double lx, lz;
        int stillTicks;
        long envAt = -9999;
        int enemies;
        boolean strong, village, ally, pet, fire;
        float lastExhaustion = -1f;
        long refreshedAt = -1;
        Map<String, Float> sums = new HashMap<>();
        Map<Integer, Integer> twists = new HashMap<>();
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State st(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> {
            State s = new State();
            s.spawn = p.level().getGameTime();
            return s;
        });
    }

    private static final UUID U_POWER = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5001");
    private static final UUID U_MANA = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5002");
    private static final UUID U_REGEN = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5003");
    private static final UUID U_CAST = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5004");
    private static final UUID U_CD = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5005");
    private static final UUID U_SPEED = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5006");
    private static final UUID U_SWIM = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5007");
    private static final UUID U_ALLY = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5008");
    private static final UUID U_PET_ATK = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d5009");
    private static final UUID U_PET_HP = UUID.fromString("3f6c2a10-5d1e-4b7a-9a11-0a1b2c3d500a");

    // ---- trigger evaluation ----

    private static boolean trigger(ServerPlayer p, State s, String t, long now) {
        Level lv = p.level();
        switch (t) {
            case "lowhp": return p.getHealth() <= p.getMaxHealth() * 0.3f;
            case "fullhp": return p.getHealth() >= p.getMaxHealth();
            case "fullmana": return mana(p) >= maxMana(p) - 0.5f;
            case "lowmana": return mana(p) <= maxMana(p) * 0.2f;
            case "hit": return now - s.lastHurt <= 60;
            case "healed": return now - s.lastHeal <= 60;
            case "fed": return now - s.lastEat <= 600;
            case "hungry": return p.getFoodData().getFoodLevel() <= 6;
            case "highxp": return p.experienceLevel >= 30;
            case "still": return s.stillTicks >= 40;
            case "sprint": return p.isSprinting();
            case "sneak": return p.isShiftKeyDown();
            case "jump": return now - s.lastJump <= 40;
            case "air": return !p.onGround() && !p.isInWater() && !p.getAbilities().flying;
            case "fall": return !p.onGround() && p.getDeltaMovement().y < -0.5;
            case "water": return p.isInWater();
            case "ride": return p.isPassenger();
            case "shield": return p.isBlocking();
            case "night": return lv.isNight();
            case "day": return lv.isDay();
            case "dawn": {
                long d = lv.getDayTime() % 24000L;
                return d >= 23000L || d < 1000L;
            }
            case "rain": return lv.isRaining();
            case "storm": return lv.isThundering();
            case "fullmoon": return lv.isNight() && lv.getMoonPhase() == 0;
            case "respawn": return now - s.spawn <= 6000;
            case "deep": return p.getY() < 40;
            case "high": return p.getY() > 120;
            case "nether": return lv.dimension() == Level.NETHER;
            case "end": return lv.dimension() == Level.END;
            case "snow": {
                BlockPos a = p.blockPosition();
                BlockState b1 = lv.getBlockState(a);
                BlockState b2 = lv.getBlockState(a.below());
                return b1.is(BlockTags.SNOW) || b2.is(BlockTags.SNOW) || b2.is(BlockTags.ICE);
            }
            case "fire": return s.fire || p.isOnFire();
            case "village": return s.village;
            case "forest": return lv.getBiome(p.blockPosition()).is(BiomeTags.IS_FOREST);
            case "desert": return lv.getBiome(p.blockPosition()).is(Biomes.DESERT);
            case "dark": return lv.getMaxLocalRawBrightness(p.blockPosition()) <= 4;
            case "light": return lv.getMaxLocalRawBrightness(p.blockPosition()) >= 12;
            case "crowd": return s.enemies >= 3;
            case "duel": return s.enemies == 1;
            case "strong": return s.strong;
            case "kill": return now - s.lastKill <= 100;
            case "first": return now - s.lastFirst <= 60;
            case "back": return now - s.lastBack <= 60;
            case "ally": return s.ally;
            case "pet": return s.pet;
            case "noarmor":
                return p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                        && p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
            case "fullarmor":
                return !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                        && !p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && !p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
            case "bare": return p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty();
            case "sword": return p.getMainHandItem().getItem() instanceof SwordItem;
            case "afterspell": return now - s.lastSpell <= 40;
            case "repeat": return now - s.lastRepeat <= 60;
            case "variety": return now - s.lastVariety <= 60;
            case "longcast": return now - s.lastLong <= 60;
            case "hold": return now - s.lastSpell >= 200;
            default: return false;
        }
    }

    private static float mana(ServerPlayer p) {
        return MagicData.getPlayerMagicData(p).getMana();
    }

    private static float maxMana(ServerPlayer p) {
        return (float) p.getAttributeValue(AttributeRegistry.MAX_MANA.get());
    }

    private static void scanEnvironment(ServerPlayer p, State s, long now) {
        if (now - s.envAt < 20) return;
        s.envAt = now;
        Level lv = p.level();
        int enemies = 0;
        boolean strong = false;
        for (Mob m : lv.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), e -> e instanceof Enemy && e.isAlive())) {
            if (m.distanceToSqr(p) <= 144) enemies++;
            if (m.getMaxHealth() >= 100) strong = true;
        }
        s.enemies = enemies;
        s.strong = strong;
        s.village = !lv.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(16)).isEmpty();
        boolean ally = false;
        for (Player ignored : lv.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(8), q -> q != p && !q.isSpectator() && q.isAlive())) {
            ally = true;
            break;
        }
        s.ally = ally;
        boolean pet = false;
        for (TamableAnimal ignoredPet : lv.getEntitiesOfClass(TamableAnimal.class, p.getBoundingBox().inflate(8), q -> q.isOwnedBy(p))) {
            pet = true;
            break;
        }
        s.pet = pet;
        boolean fire = false;
        BlockPos c = p.blockPosition();
        for (BlockPos bp : BlockPos.betweenClosed(c.offset(-5, -3, -5), c.offset(5, 3, 5))) {
            BlockState bs = lv.getBlockState(bp);
            if (bs.is(BlockTags.FIRE) || bs.getFluidState().is(FluidTags.LAVA)) {
                fire = true;
                break;
            }
        }
        s.fire = fire;
    }

    // ---- refresh: decide which combos are on, and total up their effects ----

    private static void refresh(ServerPlayer p, State s, long now) {
        if (s.refreshedAt == now) return;
        s.refreshedAt = now;
        scanEnvironment(p, s, now);
        s.sums.clear();
        s.twists.clear();
        boolean others = s.ally;
        List<Def> list = get(p);
        for (Def d : list) {
            Slot sl = s.slots.computeIfAbsent(d.id, k -> new Slot());
            boolean raw = trigger(p, s, d.trig, now);
            boolean on = raw && now >= sl.lockUntil;
            if (sl.on && !raw) {
                // the condition just ended
                if (d.tw == 0) sl.lockUntil = now + 100;
                if (d.tw == 8) sl.lockUntil = now + 200;
            }
            if (on && !sl.on) {
                sl.since = now;
                if (d.tw == 7 && p.getHealth() > 2f && !p.getAbilities().instabuild) {
                    p.hurt(p.damageSources().magic(), 1f);
                }
            }
            sl.on = on;
            if (d.tw == 5 && !on) {
                s.twists.merge(5, 1, Integer::sum);
            }
            if (!on) continue;
            float scale = 1f;
            if (d.tw == 4) scale += 0.5f * Math.min(4, (now - sl.since) / 20);
            if (d.tw == 9 && others) scale *= 0.5f;
            float v = d.p > 0 ? d.val() * scale : scale;
            s.sums.merge(d.eff, v, Float::sum);
            if (d.tw >= 0) s.twists.merge(d.tw, 1, Integer::sum);
        }
    }

    private static float sum(State s, String eff) {
        return s.sums.getOrDefault(eff, 0f);
    }

    private static int tw(State s, int i) {
        return s.twists.getOrDefault(i, 0);
    }

    /** Fresh totals for use inside an event. */
    private static State fresh(ServerPlayer p) {
        State s = st(p);
        if (get(p).isEmpty()) {
            s.sums.clear();
            s.twists.clear();
            return s;
        }
        refresh(p, s, p.level().getGameTime());
        return s;
    }

    // ---- ticking ----

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        if (now % 5 != 0) return;
        State s = st(p);
        List<Def> list = get(p);

        // standing still bookkeeping (5-tick steps)
        double dx = p.getX() - s.lx, dz = p.getZ() - s.lz;
        s.lx = p.getX();
        s.lz = p.getZ();
        if (dx * dx + dz * dz > 0.01) s.stillTicks = 0; else s.stillTicks += 5;

        if (list.isEmpty()) {
            if (!s.slots.isEmpty() || !s.sums.isEmpty()) {
                s.slots.clear();
                s.sums.clear();
                s.twists.clear();
                applyAttributes(p, s);
            }
            return;
        }
        refresh(p, s, now);
        applyAttributes(p, s);

        // hunger: give back part of the exhaustion that was just added
        float hunger = sum(s, "hunger");
        float ex = p.getFoodData().getExhaustionLevel();
        if (hunger > 0 && s.lastExhaustion >= 0 && ex > s.lastExhaustion) {
            float back = (ex - s.lastExhaustion) * Math.min(0.9f, hunger);
            p.getFoodData().setExhaustion(Math.max(0f, ex - back));
        }
        s.lastExhaustion = p.getFoodData().getExhaustionLevel();

        if (now % 20 != 0) return;

        // once a second
        float regen = sum(s, "regen");
        if (regen > 0 && p.getHealth() < p.getMaxHealth() && p.getFoodData().getFoodLevel() > 0) {
            p.heal(0.25f * regen);
        }
        if (sum(s, "convert") > 0 && mana(p) >= maxMana(p) - 0.5f && p.getHealth() < p.getMaxHealth()) {
            p.heal(1f);
        }
        if (tw(s, 3) > 0) {
            p.getFoodData().addExhaustion(0.4f * tw(s, 3));
        }
        if (sum(s, "nightvis") > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, false, false));
        }
        if (sum(s, "breath") > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, false, false));
        }
        if (sum(s, "glide") > 0 && !p.onGround() && p.getDeltaMovement().y < 0) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        }
        if (sum(s, "lowgrav") > 0 && !p.onGround()) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        }
        if (sum(s, "sense") > 0) {
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), x -> x instanceof Enemy)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
            }
        }
        applyPets(p, sum(s, "petboost"));
        applyAllies(p, sum(s, "allyboost"));
    }

    private static void applyAttributes(ServerPlayer p, State s) {
        float power = sum(s, "power") - 0.10f * tw(s, 5);
        float mana = sum(s, "maxmana") - 0.10f * tw(s, 6);
        float speed = sum(s, "speed") - 0.10f * tw(s, 1);
        TraitHandler.setModifier(p, AttributeRegistry.SPELL_POWER.get(), U_POWER, "aa_combo_power", power, AttributeModifier.Operation.MULTIPLY_BASE);
        TraitHandler.setModifier(p, AttributeRegistry.MAX_MANA.get(), U_MANA, "aa_combo_mana", mana, AttributeModifier.Operation.MULTIPLY_BASE);
        TraitHandler.setModifier(p, AttributeRegistry.MANA_REGEN.get(), U_REGEN, "aa_combo_regen", sum(s, "manaregen"), AttributeModifier.Operation.MULTIPLY_BASE);
        TraitHandler.setModifier(p, AttributeRegistry.CAST_TIME_REDUCTION.get(), U_CAST, "aa_combo_cast", sum(s, "castspeed"), AttributeModifier.Operation.MULTIPLY_BASE);
        TraitHandler.setModifier(p, AttributeRegistry.COOLDOWN_REDUCTION.get(), U_CD, "aa_combo_cd", sum(s, "cooldown"), AttributeModifier.Operation.MULTIPLY_BASE);
        TraitHandler.setModifier(p, Attributes.MOVEMENT_SPEED, U_SPEED, "aa_combo_speed", speed, AttributeModifier.Operation.MULTIPLY_BASE);
        TraitHandler.setModifier(p, ForgeMod.SWIM_SPEED.get(), U_SWIM, "aa_combo_swim", sum(s, "swim"), AttributeModifier.Operation.MULTIPLY_BASE);
    }

    private static void applyPets(ServerPlayer p, float v) {
        for (TamableAnimal pet : p.level().getEntitiesOfClass(TamableAnimal.class, p.getBoundingBox().inflate(32), q -> q.isOwnedBy(p))) {
            TraitHandler.setModifier(pet, Attributes.ATTACK_DAMAGE, U_PET_ATK, "aa_pet_atk", v, AttributeModifier.Operation.MULTIPLY_BASE);
            TraitHandler.setModifier(pet, Attributes.MAX_HEALTH, U_PET_HP, "aa_pet_hp", v, AttributeModifier.Operation.MULTIPLY_BASE);
        }
    }

    private static void applyAllies(ServerPlayer p, float v) {
        UUID id = new UUID(U_ALLY.getMostSignificantBits(), p.getUUID().getLeastSignificantBits());
        for (Player o : p.level().players()) {
            if (o == p) continue;
            boolean near = v > 0 && o.distanceToSqr(p) <= 16 * 16;
            TraitHandler.setModifier(o, AttributeRegistry.SPELL_POWER.get(), id, "aa_ally_power", near ? v : 0, AttributeModifier.Operation.MULTIPLY_BASE);
        }
    }

    // ---- events that only record when something happened ----

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        STATES.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        STATES.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            State s = st(p);
            s.spawn = p.level().getGameTime();
            s.slots.clear();
        }
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getAmount() > 0) st(p).lastHeal = p.level().getGameTime();
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItem().isEdible()) st(p).lastEat = p.level().getGameTime();
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = fresh(p);
        s.lastJump = p.level().getGameTime();
        float j = sum(s, "jumpup");
        if (j > 0) {
            Vec3 m = p.getDeltaMovement();
            p.setDeltaMovement(m.x, m.y * (1.0 + j), m.z);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && sum(fresh(p), "nofall") > 0) {
            e.setDamageMultiplier(0f);
        }
    }

    @SubscribeEvent
    public static void onKnockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && sum(fresh(p), "kbres") > 0) {
            e.setStrength(e.getStrength() * 0.3f);
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            st(p).lastKill = p.level().getGameTime();
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            float v = sum(fresh(p), "mining");
            if (v > 0) e.setNewSpeed(e.getNewSpeed() * (1f + v));
        }
    }

    @SubscribeEvent
    public static void onXp(LivingExperienceDropEvent e) {
        if (e.getAttackingPlayer() instanceof ServerPlayer p) {
            float v = sum(fresh(p), "xp");
            if (v > 0) e.setDroppedExperience(Math.round(e.getDroppedExperience() * (1f + v)));
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            float v = sum(fresh(p), "looting");
            if (v <= 0) return;
            List<ItemEntity> extra = new ArrayList<>();
            for (ItemEntity ie : e.getDrops()) {
                if (p.getRandom().nextFloat() < v) {
                    ItemStack copy = ie.getItem().copy();
                    extra.add(new ItemEntity(ie.level(), ie.getX(), ie.getY(), ie.getZ(), copy));
                }
            }
            e.getDrops().addAll(extra);
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer p && e.getEntity() instanceof Mob) {
            float v = sum(fresh(p), "stealthe");
            if (v > 0 && p.getRandom().nextFloat() < v) e.setCanceled(true);
        }
    }

    // ---- damage ----

    private static boolean inThorns;

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide) return;
        long now = victim.level().getGameTime();

        // attacker side
        if (e.getSource().getEntity() instanceof ServerPlayer a && a != victim) {
            State s = st(a);
            if (victim.getHealth() >= victim.getMaxHealth()) s.lastFirst = now;
            Vec3 toA = a.position().subtract(victim.position()).normalize();
            if (victim.getLookAngle().dot(toA) < -0.4) s.lastBack = now;
            s = fresh(a);
            float amount = e.getAmount();
            boolean melee = e.getSource().getDirectEntity() == a;
            boolean arrow = e.getSource().getDirectEntity() instanceof AbstractArrow;
            if (melee && sum(s, "melee") > 0) amount *= 1f + sum(s, "melee");
            if (arrow && sum(s, "arrow") > 0) amount *= 1f + sum(s, "arrow");
            e.setAmount(amount);
            float ls = sum(s, "lifesteal");
            if (ls > 0) a.heal(amount * ls);
            float ms = sum(s, "manasteal");
            if (ms > 0) {
                MagicData md = MagicData.getPlayerMagicData(a);
                md.setMana(Math.min(maxMana(a), md.getMana() + amount * ms));
                ArcaneHandler.syncMana(a);
            }
        }

        // victim side
        if (victim instanceof ServerPlayer p) {
            State s = st(p);
            s.lastHurt = now;
            s = fresh(p);
            float amount = e.getAmount();
            float grace = sum(s, "grace");
            if (grace > 0 && now - s.lastGrace >= 200) {
                s.lastGrace = now;
                e.setCanceled(true);
                return;
            }
            if (tw(s, 2) > 0) amount *= 1f + 0.10f * tw(s, 2);
            float guard = sum(s, "guard");
            if (guard > 0) amount *= Math.max(0.1f, 1f - guard);
            float fr = sum(s, "fireres");
            if (fr > 0 && e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) amount *= Math.max(0f, 1f - fr);
            float shield = sum(s, "manashield");
            if (shield > 0 && amount > 0) {
                MagicData md = MagicData.getPlayerMagicData(p);
                float take = Math.min(amount * Math.min(0.9f, shield), md.getMana() / 5f);
                if (take > 0) {
                    amount -= take;
                    md.setMana(md.getMana() - take * 5f);
                    ArcaneHandler.syncMana(p);
                }
            }
            float thorns = sum(s, "thorns");
            if (thorns > 0 && !inThorns && e.getSource().getEntity() instanceof LivingEntity src && src != p) {
                inThorns = true;
                try {
                    src.hurt(p.damageSources().thorns(p), Math.max(1f, amount * thorns));
                } finally {
                    inThorns = false;
                }
            }
            e.setAmount(amount);
        }
    }

    // ---- spell casting ----

    private static boolean redoing;

    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().isClientSide || redoing) return;
        State s = st(p);
        long now = p.level().getGameTime();
        String id = e.getSpellId();
        if (id != null && id.equals(s.lastSpellId) && now - s.lastSpell <= 200) s.lastRepeat = now;
        if (s.lastSchool != null && e.getSchoolType() != s.lastSchool) s.lastVariety = now;
        AbstractSpell spell = SpellRegistry.getSpell(id);
        if (spell != null && spell.getCastType() == CastType.LONG) s.lastLong = now;
        s.lastSpell = now;
        s.lastSpellId = id == null ? "" : id;
        s.lastSchool = e.getSchoolType();
        s = fresh(p);

        if (sum(s, "levelup") > 0 && now - s.lastLevelUp >= 100) {
            s.lastLevelUp = now;
            e.setSpellLevel(e.getSpellLevel() + 1);
        }
        float cut = sum(s, "manacost");
        if (cut > 0) e.setManaCost(Math.max(0, Math.round(e.getManaCost() * (1f - Math.min(0.9f, cut)))));
        float free = sum(s, "free");
        if (free > 0 && p.getRandom().nextFloat() < free) e.setManaCost(0);

        if (sum(s, "shock") > 0) {
            for (LivingEntity tgt : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), x -> x != p && x instanceof Enemy)) {
                Vec3 away = tgt.position().subtract(p.position());
                away = new Vec3(away.x, 0, away.z).normalize().scale(0.8);
                tgt.push(away.x, 0.25, away.z);
                tgt.hurtMarked = true;
            }
        }

        boolean again = false;
        float dbl = sum(s, "double");
        if (dbl > 0 && p.getRandom().nextFloat() < dbl) again = true;
        if (sum(s, "recast") > 0 && now - s.lastRecast >= 600) {
            s.lastRecast = now;
            again = true;
        }
        if (again && spell != null && e.getCastSource() != CastSource.NONE) {
            PENDING.add(new Pending(p, spell, e.getSpellLevel(), now + 20));
        }
    }

    private record Pending(ServerPlayer p, AbstractSpell spell, int level, long at) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        List<Pending> due = new ArrayList<>();
        for (Pending pd : PENDING) {
            if (!pd.p.isAlive() || pd.p.level().getGameTime() >= pd.at) due.add(pd);
        }
        PENDING.removeAll(due);
        for (Pending pd : due) {
            if (!pd.p.isAlive()) continue;
            redoing = true;
            try {
                pd.spell.onCast(pd.p.level(), pd.level, pd.p, CastSource.NONE, MagicData.getPlayerMagicData(pd.p));
            } catch (Exception ex) {
                LOGGER.warn("repeat cast failed", ex);
            } finally {
                redoing = false;
            }
        }
    }
}
