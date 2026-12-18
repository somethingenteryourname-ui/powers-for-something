package dev.powerroulette.effect;

import dev.powerroulette.Config;
import dev.powerroulette.fx.Vfx;
import dev.powerroulette.util.Fx;
import dev.powerroulette.util.Scheduler;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Every super power and curse in the roulette. */
public final class Effects {

    private static final Map<String, Effect> ALL = new LinkedHashMap<>();
    private static final Map<Tier, List<Effect>> BY_TIER = new EnumMap<>(Tier.class);

    /** Phoenix can only save you once per roll. */
    private static final Set<UUID> PHOENIX_USED = new HashSet<>();
    /** Mobs frozen by Time Stop, per player. */
    private static final Map<UUID, Set<MobEntity>> FROZEN = new HashMap<>();

    private Effects() {
    }

    public static Effect get(String id) {
        return id == null ? null : ALL.get(id);
    }

    public static List<Effect> all() {
        return new ArrayList<>(ALL.values());
    }

    public static List<Effect> of(Tier t) {
        return BY_TIER.getOrDefault(t, List.of());
    }

    private static Effect add(Effect e) {
        ALL.put(e.id, e);
        BY_TIER.computeIfAbsent(e.tier, k -> new ArrayList<>()).add(e);
        return e;
    }

    private static boolean moving(ServerPlayerEntity p) {
        Vec3d v = p.getVelocity();
        return v.x * v.x + v.z * v.z > 0.003;
    }

    private static void say(ServerPlayerEntity p, String msg, Formatting f) {
        p.sendMessage(Text.literal(msg).formatted(f), true);
    }

    static {
        // =================================================================== SUPER POWERS: mildly helpful
        add(new Effect("swift_feet", "Swift Feet", Tier.MILD, 0x7FDBFF, "You run faster (Speed I).")
                .potion(StatusEffects.SPEED, 0)
                .tick((c, age) -> {
                    if (age % 3 == 0 && moving(c.p()) && c.p().isOnGround())
                        Fx.p(c.w(), Fx.dust(0x7FDBFF, 0.8f), c.pos().add(0, 0.1, 0), 2, 0.2, 0);
                }));

        add(new Effect("spring_legs", "Spring Legs", Tier.MILD, 0x9CFF57, "You jump much higher (Jump Boost II) and take less fall damage.")
                .potion(StatusEffects.JUMP_BOOST, 1)
                .attr(EntityAttributes.SAFE_FALL_DISTANCE, 4, Operation.ADD_VALUE)
                .tick((c, age) -> {
                    if (age % 4 == 0 && !c.p().isOnGround() && c.p().getVelocity().y > 0.1)
                        Fx.p(c.w(), ParticleTypes.HAPPY_VILLAGER, c.pos(), 2, 0.2, 0);
                }));

        add(new Effect("cat_eyes", "Cat Eyes", Tier.MILD, 0xFFE066, "You can see in the dark (Night Vision).")
                .potion(StatusEffects.NIGHT_VISION, 0)
                .start(c -> Fx.p(c.w(), ParticleTypes.GLOW, c.eye(), 20, 0.3, 0.02)));

        add(new Effect("quick_hands", "Quick Hands", Tier.MILD, 0xFFC94D, "You mine and chop faster (Haste II).")
                .potion(StatusEffects.HASTE, 1)
                .tick((c, age) -> {
                    if (age % 10 == 0 && c.p().handSwinging)
                        Fx.p(c.w(), ParticleTypes.ELECTRIC_SPARK, c.eye().add(c.look()), 4, 0.2, 0.05);
                }));

        add(new Effect("endless_snack", "Endless Snack", Tier.MILD, 0xFF9F43, "You never get hungry.")
                .tick((c, age) -> {
                    if (age % 20 != 0) return;
                    c.p().getHungerManager().setFoodLevel(20);
                    c.p().getHungerManager().setSaturationLevel(Math.max(5f, c.p().getHungerManager().getSaturationLevel()));
                })
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_PLAYER_BURP, 1f, 1f)));

        add(new Effect("feather_fall", "Feather Fall", Tier.MILD, 0xF5F5F5, "Falling never hurts you.")
                .flag(Effect.Flag.NO_FALL)
                .tick((c, age) -> {
                    if (age % 3 == 0 && c.p().getVelocity().y < -0.3)
                        Fx.p(c.w(), ParticleTypes.WHITE_ASH, c.pos(), 6, 0.4, 0.02);
                }));

        add(new Effect("merfolk", "Merfolk", Tier.MILD, 0x2EC4F1, "Breathe underwater and swim like a dolphin.")
                .potion(StatusEffects.WATER_BREATHING, 0)
                .potion(StatusEffects.DOLPHINS_GRACE, 0)
                .potion(StatusEffects.CONDUIT_POWER, 0)
                .tick((c, age) -> {
                    if (age % 5 == 0 && c.p().isTouchingWater())
                        Fx.p(c.w(), ParticleTypes.NAUTILUS, c.mid(), 4, 0.5, 0.1);
                }));

        add(new Effect("magnet_hands", "Magnet Hands", Tier.MILD, 0xE84393, "Items and XP fly to you from 12 blocks away.")
                .tick((c, age) -> {
                    if (age % 2 != 0) return;
                    Vec3d to = c.mid();
                    Box box = Box.of(to, 24, 16, 24);
                    for (ItemEntity it : c.w().getEntitiesByClass(ItemEntity.class, box, i -> i.isAlive() && !i.cannotPickup())) {
                        Vec3d d = to.subtract(it.getEntityPos());
                        if (d.length() > 1.2) Moves.setVel(it, d.normalize().multiply(0.45));
                        if (age % 6 == 0) Fx.p(c.w(), Fx.dust(0xE84393, 0.7f), it.getEntityPos(), 1, 0.05, 0);
                    }
                    for (ExperienceOrbEntity orb : c.w().getEntitiesByClass(ExperienceOrbEntity.class, box, o -> o.isAlive())) {
                        Vec3d d = to.subtract(orb.getEntityPos());
                        if (d.length() > 1.0) Moves.setVel(orb, d.normalize().multiply(0.5));
                    }
                }));

        // =================================================================== SUPER POWERS: strong
        add(new Effect("regen_aura", "Regeneration Aura", Tier.STRONG, 0xFF6B9D, "You heal fast (Regeneration II).")
                .potion(StatusEffects.REGENERATION, 1)
                .tick((c, age) -> {
                    if (age % 15 == 0) Fx.ring(c.w(), ParticleTypes.HEART, c.pos().add(0, 2.3, 0), 0.6, 3, age * 0.2);
                    if (age % 4 == 0) Fx.ring(c.w(), Fx.dust(0xFF6B9D, 0.9f), c.pos().add(0, 0.1, 0), 1.1, 10, age * 0.1);
                }));

        add(new Effect("iron_skin", "Iron Skin", Tier.STRONG, 0xB8C2CC, "You take much less damage and can't be knocked back.")
                .potion(StatusEffects.RESISTANCE, 1)
                .attr(EntityAttributes.ARMOR, 8, Operation.ADD_VALUE)
                .attr(EntityAttributes.KNOCKBACK_RESISTANCE, 1, Operation.ADD_VALUE)
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_ANVIL_PLACE, 1f, 0.8f))
                .onHurt((c, src, amt) -> {
                    Fx.p(c.w(), ParticleTypes.CRIT, c.mid(), 12, 0.4, 0.2);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ITEM_SHIELD_BLOCK, 0.8f, 0.8f);
                })
                .tick((c, age) -> {
                    if (age % 8 == 0) Fx.p(c.w(), Fx.dust(0xB8C2CC, 1f), c.mid(), 3, 0.4, 0);
                }));

        add(new Effect("berserker", "Berserker", Tier.STRONG, 0xE63946, "You hit way harder and move faster (Strength II, Speed I).")
                .potion(StatusEffects.STRENGTH, 1)
                .potion(StatusEffects.SPEED, 0)
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_RAVAGER_ROAR, 1f, 1.2f))
                .onHit((c, t, amt, src) -> {
                    Fx.p(c.w(), ParticleTypes.CRIT, t.getEntityPos().add(0, t.getHeight() / 2, 0), 14, 0.3, 0.3);
                    Fx.p(c.w(), Fx.dust(0xE63946, 1.4f), t.getEntityPos().add(0, t.getHeight() / 2, 0), 10, 0.3, 0);
                })
                .tick((c, age) -> {
                    if (age % 6 == 0) Fx.p(c.w(), Fx.dust(0xE63946, 1.1f), c.mid(), 3, 0.35, 0);
                    if (age % 40 == 0) Fx.p(c.w(), ParticleTypes.ANGRY_VILLAGER, c.eye().add(0, 0.5, 0), 1, 0.2, 0);
                }));

        add(new Effect("flame_walker", "Flame Walker", Tier.STRONG, 0xFF7A00, "Fire and lava can't hurt you, and your hits set things on fire.")
                .flag(Effect.Flag.FIRE_IMMUNE)
                .potion(StatusEffects.FIRE_RESISTANCE, 0)
                .onHit((c, t, amt, src) -> {
                    t.setOnFireFor(6);
                    Fx.p(c.w(), ParticleTypes.FLAME, t.getEntityPos().add(0, t.getHeight() / 2, 0), 16, 0.3, 0.06);
                })
                .tick((c, age) -> {
                    if (age % 2 == 0 && moving(c.p())) Fx.p(c.w(), ParticleTypes.FLAME, c.pos().add(0, 0.1, 0), 2, 0.15, 0.01);
                    if (age % 10 == 0) Fx.p(c.w(), ParticleTypes.SMALL_FLAME, c.mid(), 4, 0.4, 0.01);
                })
                .start(c -> {
                    Fx.ringOut(c.w(), ParticleTypes.FLAME, c.pos().add(0, 0.2, 0), 0.5, 40, 0.3);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ITEM_FIRECHARGE_USE, 1f, 0.8f);
                }));

        add(new Effect("double_jump", "Double Jump", Tier.STRONG, 0x80FFDB, "Press jump again in mid-air to jump a second time.")
                .flag(Effect.Flag.DOUBLE_JUMP)
                .attr(EntityAttributes.SAFE_FALL_DISTANCE, 6, Operation.ADD_VALUE)
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_BREEZE_JUMP, 1f, 1f)));

        add(new Effect("vampire_fangs", "Vampire Fangs", Tier.STRONG, 0x9B1B30, "Every hit you land heals you for 40% of the damage.")
                .onHit((c, t, amt, src) -> {
                    c.p().heal(amt * 0.4f);
                    Vec3d from = t.getEntityPos().add(0, t.getHeight() / 2, 0);
                    Fx.line(c.w(), Fx.dust(0x9B1B30, 1.0f), from, c.mid(), 0.4, 1, 0.05);
                    Fx.p(c.w(), ParticleTypes.HEART, c.eye().add(0, 0.4, 0), 1, 0.2, 0);
                })
                .tick((c, age) -> {
                    if (age % 12 == 0) Fx.p(c.w(), ParticleTypes.DRIPPING_LAVA, c.eye().add(c.look().multiply(0.3)), 1, 0.15, 0);
                })
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_WITHER_HURT, 0.6f, 1.6f)));

        add(new Effect("spiked_hide", "Spiked Hide", Tier.STRONG, 0x6AB04C, "Anything that hits you takes the damage back, and more.")
                .onHurt((c, src, amt) -> {
                    if (src.getAttacker() instanceof LivingEntity a && a != c.p()) {
                        Moves.hit(c, a, amt * 0.8f + 2f);
                        Moves.knockFrom(a, c.pos(), 0.6, 0.2);
                        Fx.line(c.w(), ParticleTypes.CRIT, c.mid(), a.getEntityPos().add(0, a.getHeight() / 2, 0), 0.3, 1, 0.05);
                        Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1f, 0.8f);
                    }
                })
                .tick((c, age) -> {
                    if (age % 10 == 0) Fx.sphere(c.w(), Fx.dust(0x6AB04C, 0.7f), c.mid(), 0.9, 10);
                }));

        // =================================================================== SUPER POWERS: epic
        add(new Effect("storm_caller", "Storm Caller", Tier.EPIC, 0x74B9FF, "Call down lightning. Lightning can't hurt you.")
                .flag(Effect.Flag.LIGHTNING_IMMUNE)
                .ability("Thunder Strike", "lightning hits where you look, and chains to monsters near it", 40, c -> {
                    Vec3d at = Moves.ground(c.w(), Moves.aim(c, 60));
                    if (at.distanceTo(c.pos()) < 3) return false;
                    Anim.lightning(c.w(), at, false);
                    Anim.groundRing(c, at, 0x74B9FF, 6f, 4, 4, 8);
                    int chains = 0;
                    for (LivingEntity e : Moves.enemies(c, at, 9)) {
                        if (chains++ >= 4) break;
                        int delay = chains * 3;
                        Scheduler.later(c.p(), delay, () -> {
                            if (!e.isAlive()) return;
                            Fx.zigzag(c.w(), ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), e.getEntityPos().add(0, 1, 0), 6, 0.5);
                            Anim.lightning(c.w(), e.getEntityPos(), false);
                        });
                    }
                    Fx.shake(c.w(), at, 1.2f, 20);
                    return true;
                })
                .tick((c, age) -> {
                    if (age % 6 == 0) Fx.p(c.w(), ParticleTypes.ELECTRIC_SPARK, c.mid(), 3, 0.4, 0.05);
                })
                .start(c -> {
                    Anim.lightning(c.w(), c.pos().add(4, 0, 0), true);
                    Anim.lightning(c.w(), c.pos().add(-4, 0, 0), true);
                }));

        add(new Effect("blink", "Blink", Tier.EPIC, 0xA29BFE, "Teleport wherever you look.")
                .flag(Effect.Flag.NO_FALL)
                .ability("Blink", "teleport up to 40 blocks where you look", 30, c -> {
                    Vec3d aim = Moves.aim(c, 40);
                    Vec3d back = aim.subtract(c.look().multiply(0.8));
                    Vec3d spot = Moves.safeSpot(c, back);
                    if (spot == null) spot = Moves.safeSpot(c, back.add(0, 1, 0));
                    if (spot == null) {
                        say(c.p(), "No room to blink there.", Formatting.RED);
                        return false;
                    }
                    Vec3d from = c.mid();
                    Anim.flash(c, from, Vfx.Sprite.SHELL, 0xA29BFE, 2.5f, 2, 1, 4);
                    Fx.p(c.w(), ParticleTypes.REVERSE_PORTAL, from, 40, 0.4, 0.2);
                    Fx.line(c.w(), Fx.dust(0xA29BFE, 1f), from, spot.add(0, 1, 0), 0.5, 1, 0.1);
                    Moves.teleport(c, spot);
                    Vec3d to = spot.add(0, 1, 0);
                    Anim.flash(c, to, Vfx.Sprite.FLARE, 0xFFFFFF, 2f, 1, 1, 4);
                    Fx.p(c.w(), ParticleTypes.PORTAL, to, 50, 0.5, 0.5);
                    Fx.sound(c.w(), to, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);
                    return true;
                })
                .tick((c, age) -> {
                    if (age % 8 == 0) Fx.p(c.w(), ParticleTypes.PORTAL, c.mid(), 4, 0.4, 0.3);
                }));

        add(new Effect("flight", "Flight", Tier.EPIC, 0xFFF3B0, "You can fly! (double-tap jump, like creative)")
                .flag(Effect.Flag.FLIGHT)
                .tick((c, age) -> {
                    if (c.p().getAbilities().flying && age % 2 == 0)
                        Fx.wings(c.w(), Fx.dust(0xFFF3B0, 0.9f), c.p(), 1.8, Math.sin(age * 0.3) * 0.4);
                })
                .start(c -> {
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP, 1f, 1.4f);
                    Scheduler.repeat(c.p(), 30, age -> Fx.wings(c.w(), Fx.dust(0xFFF3B0, 1.3f), c.p(), 2.4, Math.sin(age * 0.4) * 0.6));
                    say(c.p(), "Double-tap jump to fly!", Formatting.YELLOW);
                }));

        add(new Effect("giant", "Giant", Tier.EPIC, 0x8D6E63, "You grow twice as big: more health, reach, damage and speed.")
                .attr(EntityAttributes.SCALE, 1.0, Operation.ADD_MULTIPLIED_BASE)
                .attr(EntityAttributes.MAX_HEALTH, 20, Operation.ADD_VALUE)
                .attr(EntityAttributes.ATTACK_DAMAGE, 5, Operation.ADD_VALUE)
                .attr(EntityAttributes.ENTITY_INTERACTION_RANGE, 2.5, Operation.ADD_VALUE)
                .attr(EntityAttributes.BLOCK_INTERACTION_RANGE, 2.5, Operation.ADD_VALUE)
                .attr(EntityAttributes.STEP_HEIGHT, 1.0, Operation.ADD_VALUE)
                .attr(EntityAttributes.MOVEMENT_SPEED, 0.25, Operation.ADD_MULTIPLIED_BASE)
                .attr(EntityAttributes.SAFE_FALL_DISTANCE, 6, Operation.ADD_VALUE)
                .start(c -> {
                    c.p().heal(20);
                    Fx.p(c.w(), ParticleTypes.EXPLOSION, c.pos().add(0, 1, 0), 6, 1, 0);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_RAVAGER_ROAR, 1.2f, 0.6f);
                    Fx.shake(c.w(), c.pos(), 1.5f, 20);
                })
                .tick((c, age) -> {
                    if (age % 12 == 0 && moving(c.p()) && c.p().isOnGround()) {
                        Fx.p(c.w(), ParticleTypes.POOF, c.pos(), 4, 0.5, 0.02);
                        Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_STONE_PLACE, 0.6f, 0.5f);
                    }
                }));

        add(new Effect("fireball_barrage", "Fireball Barrage", Tier.EPIC, 0xFF4500, "Shoot exploding fireballs. Explosions can't hurt you.")
                .flag(Effect.Flag.EXPLOSION_IMMUNE)
                .ability("Fireball Barrage", "shoot 4 fireballs where you look", 50, c -> {
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_GHAST_WARN, 0.6f, 1.4f);
                    Scheduler.repeat(c.p(), 12, age -> {
                        if (age % 3 != 0) return;
                        Vec3d look = c.p().getRotationVector();
                        Vec3d dir = look.add(Fx.rand(-0.06, 0.06), Fx.rand(-0.04, 0.04), Fx.rand(-0.06, 0.06)).normalize();
                        Vec3d spawn = c.p().getEyePos().add(look.multiply(1.6));
                        FireballEntity fb = new FireballEntity(c.w(), c.p(), dir, Config.get().powerBlockDamage ? 1 : 0);
                        fb.setPosition(spawn);
                        c.w().spawnEntity(fb);
                        Fx.p(c.w(), ParticleTypes.FLAME, spawn, 16, 0.2, 0.08);
                        Fx.sound(c.w(), spawn, SoundEvents.ENTITY_GHAST_SHOOT, 0.8f, 0.9f + age * 0.03f);
                    });
                    return true;
                })
                .tick((c, age) -> {
                    if (age % 5 == 0) Fx.p(c.w(), ParticleTypes.SMALL_FLAME, c.eye().add(c.look().multiply(0.6)).add(0, -0.4, 0), 2, 0.1, 0.01);
                }));

        add(new Effect("shockwave_fists", "Shockwave Fists", Tier.EPIC, 0x00CEC9, "Every punch sends out a shockwave that blasts monsters away.")
                .onHit((c, t, amt, src) -> {
                    if (src.getSource() != c.p()) return; // melee only
                    Vec3d at = t.getEntityPos();
                    for (LivingEntity e : Moves.enemies(c, at, 5)) {
                        if (e != t) Moves.hit(c, e, 6f);
                        Moves.knockFrom(e, c.pos(), 1.4, 0.5);
                    }
                    Moves.knockFrom(t, c.pos(), 1.6, 0.5);
                    Fx.shockwave(c.p(), c.w(), Fx.dust(0x00CEC9, 1.3f), at.add(0, 0.2, 0), 5, 6, 40);
                    Anim.groundRing(c, at, 0x00CEC9, 9f, 4, 1, 5);
                    Fx.p(c.w(), ParticleTypes.SONIC_BOOM, at.add(0, 1, 0), 1, 0, 0);
                    Fx.sound(c.w(), at, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.6f, 1.4f);
                    Fx.shake(c.w(), at, 0.7f, 10);
                })
                .tick((c, age) -> {
                    if (age % 8 == 0) Fx.p(c.w(), Fx.dust(0x00CEC9, 0.9f), c.eye().add(c.look().multiply(0.5)).add(0, -0.5, 0), 2, 0.15, 0);
                }));

        add(new Effect("phoenix", "Phoenix", Tier.EPIC, 0xFFA502, "If you would die, you burst into flames and come back to life (once).")
                .start(c -> {
                    PHOENIX_USED.remove(c.p().getUuid());
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_BLAZE_AMBIENT, 1f, 0.8f);
                })
                .onDeath(c -> {
                    ServerPlayerEntity p = c.p();
                    if (!PHOENIX_USED.add(p.getUuid())) return false;
                    p.setHealth(p.getMaxHealth());
                    p.clearStatusEffects();
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 600, 0));
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 300, 2));
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 1200, 3));
                    Vec3d at = c.pos();
                    for (LivingEntity e : Moves.enemies(c, at, 9)) {
                        Moves.hit(c, e, 20);
                        e.setOnFireFor(10);
                        Moves.knockFrom(e, at, 2.0, 0.8);
                    }
                    Scheduler.repeat(p, 40, age -> {
                        Fx.wings(c.w(), ParticleTypes.FLAME, p, 2.6, Math.sin(age * 0.4) * 0.6);
                        Fx.wings(c.w(), Fx.dust(0xFFB000, 1.5f), p, 2.4, Math.sin(age * 0.4) * 0.6);
                        if (age < 12) Fx.ringOut(c.w(), ParticleTypes.FLAME, p.getEntityPos().add(0, 0.2, 0), 0.5 + age * 0.8, 50, 0.4);
                    });
                    Fx.sphereVel(c.w(), ParticleTypes.FLAME, c.mid(), 0.5, 200, 0.8);
                    Anim.pillar(c, at, 0xFF6A00, 2.5f, 20, 3, 15, 10);
                    Fx.sound(c.w(), at, SoundEvents.ITEM_TOTEM_USE, 1f, 1.2f);
                    Fx.sound(c.w(), at, SoundEvents.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
                    Fx.shake(c.w(), at, 2f, 20);
                    say(p, "You rise from the ashes!", Formatting.GOLD);
                    return true;
                })
                .tick((c, age) -> {
                    if (!PHOENIX_USED.contains(c.p().getUuid()) && age % 6 == 0)
                        Fx.p(c.w(), ParticleTypes.FLAME, c.pos().add(0, 2.2, 0), 2, 0.25, 0.01);
                }));

        // =================================================================== SUPER POWERS: overpowered
        add(new Effect("god_mode", "God Mode", Tier.OVERPOWERED, 0xFFD700, "Nothing can hurt you, and you hit like a truck (Strength III).")
                .flag(Effect.Flag.GOD, Effect.Flag.NO_FALL, Effect.Flag.FIRE_IMMUNE)
                .potion(StatusEffects.STRENGTH, 2)
                .potion(StatusEffects.SPEED, 1)
                .tick((c, age) -> {
                    if (age % 2 == 0) Fx.ring(c.w(), Fx.dust(0xFFD700, 0.9f), c.pos().add(0, c.p().getHeight() + 0.35, 0), 0.4, 10, age * 0.15);
                    if (age % 10 == 0) Fx.p(c.w(), ParticleTypes.END_ROD, c.mid(), 2, 0.4, 0.02);
                }));

        add(new Effect("meteor_storm", "Meteor Storm", Tier.OVERPOWERED, 0xFF3F00, "Rain meteors from the sky. Explosions can't hurt you.")
                .flag(Effect.Flag.EXPLOSION_IMMUNE)
                .ability("Meteor Storm", "8 meteors crash down where you look", 120, c -> {
                    Vec3d at = Moves.aim(c, 80);
                    if (at.distanceTo(c.pos()) < 6) {
                        say(c.p(), "Too close! Aim further away.", Formatting.RED);
                        return false;
                    }
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_WITHER_SPAWN, 0.6f, 1.5f);
                    for (int i = 0; i < 8; i++) {
                        int delay = i * 5;
                        Vec3d spot = at.add(Fx.rand(-6, 6), 0, Fx.rand(-6, 6));
                        Scheduler.later(c.p(), delay, () -> Moves.meteor(c, spot, Blocks.MAGMA_BLOCK.getDefaultState(), 0xFF3F00,
                                8, 14, 3f, Config.get().powerBlockDamage, c.p()));
                    }
                    return true;
                })
                .tick((c, age) -> {
                    if (age % 6 == 0) Fx.p(c.w(), ParticleTypes.LAVA, c.pos().add(0, 2.2, 0), 1, 0.3, 0);
                }));

        add(new Effect("death_touch", "Death Touch", Tier.OVERPOWERED, 0x2D3436, "Anything you hit dies instantly.")
                .onHit((c, t, amt, src) -> {
                    if (!t.isAlive() || t instanceof ServerPlayerEntity) return;
                    Vec3d at = t.getEntityPos().add(0, t.getHeight() / 2, 0);
                    Moves.hit(c, t, t.getHealth() + 1000f);
                    Fx.p(c.w(), ParticleTypes.SOUL, at, 20, 0.4, 0.08);
                    Fx.p(c.w(), ParticleTypes.SCULK_SOUL, at, 10, 0.3, 0.05);
                    Anim.flash(c, at, Vfx.Sprite.SHELL, 0x111111, 2.5f, 2, 1, 5);
                    Fx.sound(c.w(), at, SoundEvents.ENTITY_WITHER_HURT, 0.8f, 0.5f);
                    Fx.sound(c.w(), at, SoundEvents.PARTICLE_SOUL_ESCAPE, 1.5f, 0.8f);
                })
                .tick((c, age) -> {
                    if (age % 3 == 0) Fx.p(c.w(), ParticleTypes.SOUL_FIRE_FLAME, c.eye().add(c.look().multiply(0.6)).add(0, -0.45, 0), 1, 0.08, 0.01);
                    if (age % 10 == 0) Fx.p(c.w(), ParticleTypes.SMOKE, c.mid(), 4, 0.4, 0.01);
                })
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.6f)));

        add(new Effect("time_stop", "Time Stop", Tier.OVERPOWERED, 0xDFE6E9, "Every mob within 20 blocks of you is frozen in time.")
                .start(c -> {
                    Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_BELL_RESONATE, 1.5f, 0.5f);
                    Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.5f, 0.5f);
                    Anim.groundRing(c, c.pos(), 0xDFE6E9, 40f, 12, 4, 10);
                    Fx.sphereVel(c.w(), Fx.dust(0xFFFFFF, 1.5f), c.mid(), 0.5, 200, 1.2);
                })
                .tick((c, age) -> {
                    Set<MobEntity> set = FROZEN.computeIfAbsent(c.p().getUuid(), k -> new HashSet<>());
                    if (age % 2 == 0) {
                        for (MobEntity m : Moves.mobs(c, c.pos(), 20)) {
                            if (set.add(m)) {
                                m.addCommandTag(Hooks.FROZEN);
                                m.setAiDisabled(true);
                                Fx.p(c.w(), Fx.dust(0xFFFFFF, 1.2f), m.getEntityPos().add(0, m.getHeight() / 2, 0), 10, 0.3, 0);
                            }
                            m.setVelocity(Vec3d.ZERO);
                        }
                    }
                    // mobs that are now far away start moving again
                    set.removeIf(m -> {
                        if (m.isRemoved() || !m.isAlive()) return true;
                        if (m.getEntityPos().squaredDistanceTo(c.pos()) > 26 * 26) {
                            unfreeze(m);
                            return true;
                        }
                        if (age % 10 == 0) Fx.p(c.w(), Fx.dust(0xB2BEC3, 0.8f), m.getEntityPos().add(0, m.getHeight() + 0.3, 0), 2, 0.2, 0);
                        return false;
                    });
                    if (age % 20 == 0) Fx.ring(c.w(), Fx.dust(0xDFE6E9, 1f), c.pos().add(0, 0.1, 0), 20, 120, age * 0.01);
                    if (age % 40 == 0) Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_COMPARATOR_CLICK, 0.6f, 0.5f);
                })
                .end(c -> {
                    Set<MobEntity> set = FROZEN.remove(c.p().getUuid());
                    if (set != null) for (MobEntity m : set) unfreeze(m);
                    Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1.2f, 1.6f);
                }));

        add(new Effect("black_hole", "Black Hole", Tier.OVERPOWERED, 0x6C5CE7, "Open black holes that swallow monsters.")
                .ability("Black Hole", "a black hole where you look pulls in and crushes monsters", 160, c -> {
                    Vec3d at = Moves.aim(c, 40);
                    if (at.distanceTo(c.pos()) < 5) at = c.eye().add(c.look().multiply(8));
                    Vec3d center = at.add(0, 1.5, 0);
                    int life = 120;
                    DisplayEntity core = Vfx.glow(c.w(), center, Vfx.Sprite.SHELL, 0x050008, 0.1f, life + 10);
                    DisplayEntity halo = Vfx.glow(c.w(), center, Vfx.Sprite.RING, 0x6C5CE7, 0.1f, life + 10);
                    DisplayEntity disk = Vfx.sprite(c.w(), center, Vfx.Sprite.RING, 0xA29BFE, DisplayEntity.BillboardMode.FIXED, 0.1f, life + 10);
                    Vfx.next(c.p(), () -> {
                        Vfx.scaleTo(core, 3f, 14);
                        Vfx.scaleTo(halo, 5.5f, 14);
                        Vfx.scaleTo(disk, 9f, 14);
                    });
                    Scheduler.later(c.p(), life, () -> {
                        Vfx.scaleTo(core, 0.01f, 8);
                        Vfx.scaleTo(halo, 0.01f, 8);
                        Vfx.scaleTo(disk, 0.01f, 8);
                    });
                    Fx.sound(c.w(), center, SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 1.5f, 0.5f);
                    Fx.sound(c.w(), center, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.8f, 0.6f);
                    Scheduler.repeat(c.p(), life, age -> {
                        Fx.sphereVel(c.w(), Fx.dust(0x6C5CE7, 1.2f), center, 6, 14, -0.35);
                        Fx.ring(c.w(), Fx.dust(0xA29BFE, 1f), center, 4.5, 24, age * 0.3);
                        for (LivingEntity e : Moves.enemies(c, center, 14)) {
                            Vec3d d = center.subtract(e.getEntityPos().add(0, e.getHeight() / 2, 0));
                            double dist = d.length();
                            Moves.setVel(e, d.normalize().multiply(Math.min(0.9, 0.25 + 3.0 / Math.max(1, dist))));
                            if (dist < 3 && age % 5 == 0) Moves.hit(c, e, 4f);
                        }
                        if (age % 20 == 0) Fx.sound(c.w(), center, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.4f, 0.4f);
                    });
                    Scheduler.later(c.p(), life, () -> {
                        for (LivingEntity e : Moves.enemies(c, center, 8)) {
                            Moves.hit(c, e, 18f);
                            Moves.knockFrom(e, center, 1.8, 0.6);
                        }
                        Fx.sphereVel(c.w(), Fx.dust(0xA29BFE, 1.8f), center, 0.5, 160, 1.0);
                        Fx.sound(c.w(), center, SoundEvents.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
                        Fx.shake(c.w(), center, 2f, 24);
                    });
                    return true;
                })
                .tick((c, age) -> {
                    if (age % 4 == 0) Fx.ring(c.w(), Fx.dust(0x6C5CE7, 0.8f), c.mid(), 0.8, 8, age * 0.4);
                }));

        add(new Effect("avatar", "Avatar", Tier.OVERPOWERED, 0x00FFAA, "Everything at once: fly, super speed, super strength, tough skin, fast healing.")
                .flag(Effect.Flag.FLIGHT, Effect.Flag.NO_FALL, Effect.Flag.FIRE_IMMUNE)
                .potion(StatusEffects.SPEED, 2)
                .potion(StatusEffects.STRENGTH, 2)
                .potion(StatusEffects.RESISTANCE, 2)
                .potion(StatusEffects.REGENERATION, 2)
                .potion(StatusEffects.HASTE, 2)
                .potion(StatusEffects.NIGHT_VISION, 0)
                .tick((c, age) -> {
                    if (age % 3 == 0) Fx.spiral(c.w(), Fx.dust(0x00FFAA, 0.9f), c.pos(), 0.8, 2.0, 1, 4, age * 0.3);
                    if (c.p().getAbilities().flying && age % 2 == 0)
                        Fx.wings(c.w(), Fx.dust(0x00FFAA, 1f), c.p(), 2.2, Math.sin(age * 0.3) * 0.5);
                })
                .start(c -> say(c.p(), "Double-tap jump to fly!", Formatting.AQUA)));

        // =================================================================== CURSES: barely noticeable
        add(new Effect("sluggish", "Sluggish", Tier.BARELY, 0x95A5A6, "You walk a little slower (Slowness I).")
                .potion(StatusEffects.SLOWNESS, 0));

        add(new Effect("soft_hands", "Soft Hands", Tier.BARELY, 0xB2A58A, "You mine a little slower (Mining Fatigue I).")
                .potion(StatusEffects.MINING_FATIGUE, 0));

        add(new Effect("hollow_stomach", "Hollow Stomach", Tier.BARELY, 0x8E7F5A, "You get hungry faster (Hunger I).")
                .potion(StatusEffects.HUNGER, 0));

        add(new Effect("noodle_arms", "Noodle Arms", Tier.BARELY, 0xF7DC6F, "Your hits are weaker (Weakness I).")
                .potion(StatusEffects.WEAKNESS, 0));

        add(new Effect("hiccups", "Hiccups", Tier.BARELY, 0x82CCDD, "Every few seconds you hiccup and hop.")
                .tick((c, age) -> {
                    if (age % 90 != 45) return;
                    if (c.p().isOnGround()) Moves.push(c.p(), new Vec3d(0, 0.38, 0));
                    Fx.p(c.w(), ParticleTypes.BUBBLE_POP, c.eye(), 8, 0.2, 0.05);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_PLAYER_BURP, 0.8f, 1.6f);
                }));

        add(new Effect("allergies", "Allergies", Tier.BARELY, 0xC8E6A0, "You keep sneezing, which pushes you back a bit.")
                .tick((c, age) -> {
                    if (age % 140 == 100) Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_PANDA_PRE_SNEEZE, 1f, 1.2f);
                    if (age % 140 != 120) return;
                    Vec3d look = c.look();
                    Moves.push(c.p(), new Vec3d(-look.x * 0.5, 0.1, -look.z * 0.5));
                    Fx.p(c.w(), ParticleTypes.SNEEZE, c.eye().add(look.multiply(0.5)), 14, 0.2, 0.08);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_PANDA_SNEEZE, 1f, 1.3f);
                }));

        // =================================================================== CURSES: annoying
        add(new Effect("butterfingers", "Butterfingers", Tier.ANNOYING, 0xF8C291, "Every so often you drop what you're holding.")
                .tick((c, age) -> {
                    int phase = age % 260;
                    ServerPlayerEntity p = c.p();
                    if (phase == 200 && !p.getMainHandStack().isEmpty()) {
                        say(p, "Your hands feel slippery...", Formatting.GOLD);
                        Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_SLIME_SQUISH, 1f, 1.2f);
                    }
                    if (phase > 200 && phase < 240 && phase % 4 == 0) Fx.p(c.w(), ParticleTypes.ITEM_SLIME, c.eye().add(c.look()).add(0, -0.4, 0), 2, 0.1, 0);
                    if (phase != 240) return;
                    ItemStack held = p.getMainHandStack();
                    if (held.isEmpty()) return;
                    ItemStack drop = held.copy();
                    p.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
                    Vec3d at = c.eye().add(c.look().multiply(0.4)).add(0, -0.3, 0);
                    ItemEntity it = new ItemEntity(c.w(), at.x, at.y, at.z, drop);
                    it.setPickupDelay(40);
                    it.setVelocity(c.look().x * 0.3 + Fx.rand(-0.1, 0.1), 0.25, c.look().z * 0.3 + Fx.rand(-0.1, 0.1));
                    c.w().spawnEntity(it);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_ITEM_PICKUP, 1f, 0.5f);
                    say(p, "Oops! You dropped it.", Formatting.RED);
                }));

        add(new Effect("hotbar_shuffle", "Hotbar Shuffle", Tier.ANNOYING, 0x48DBFB, "Your hotbar gets shuffled every 15 seconds.")
                .tick((c, age) -> {
                    if (age % 300 != 150) return;
                    ServerPlayerEntity p = c.p();
                    List<ItemStack> bar = new ArrayList<>();
                    for (int i = 0; i < 9; i++) bar.add(p.getInventory().getStack(i));
                    Collections.shuffle(bar);
                    for (int i = 0; i < 9; i++) p.getInventory().setStack(i, bar.get(i));
                    p.getInventory().markDirty();
                    Fx.ring(c.w(), ParticleTypes.ENCHANT, c.mid(), 0.9, 20, 0);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ITEM_BOOK_PAGE_TURN, 1.5f, 0.8f);
                    say(p, "Your hotbar got shuffled!", Formatting.AQUA);
                }));

        add(new Effect("unstable_phase", "Unstable Phase", Tier.ANNOYING, 0x8E44AD, "Every 15 seconds you teleport somewhere random nearby.")
                .tick((c, age) -> {
                    int phase = age % 300;
                    if (phase >= 260 && phase < 300 && phase % 4 == 0) Fx.p(c.w(), ParticleTypes.PORTAL, c.mid(), 10, 0.4, 0.6);
                    if (phase != 299) return;
                    for (int tries = 0; tries < 12; tries++) {
                        double a = Fx.rand(0, Math.PI * 2);
                        double d = Fx.rand(6, 14);
                        Vec3d target = Moves.ground(c.w(), c.pos().add(Math.cos(a) * d, 2, Math.sin(a) * d));
                        Vec3d spot = Moves.safeSpot(c, target);
                        if (spot == null) continue;
                        Fx.p(c.w(), ParticleTypes.REVERSE_PORTAL, c.mid(), 40, 0.4, 0.2);
                        Moves.teleport(c, spot);
                        Fx.p(c.w(), ParticleTypes.PORTAL, spot.add(0, 1, 0), 50, 0.5, 0.5);
                        Fx.sound(c.w(), spot, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
                        break;
                    }
                }));

        add(new Effect("tiny", "Tiny", Tier.ANNOYING, 0xFDA7DF, "You shrink! Less health, less reach, weaker hits.")
                .attr(EntityAttributes.SCALE, -0.6, Operation.ADD_MULTIPLIED_BASE)
                .attr(EntityAttributes.MAX_HEALTH, -10, Operation.ADD_VALUE)
                .attr(EntityAttributes.ATTACK_DAMAGE, -0.5, Operation.ADD_MULTIPLIED_TOTAL)
                .attr(EntityAttributes.ENTITY_INTERACTION_RANGE, -1.0, Operation.ADD_VALUE)
                .attr(EntityAttributes.BLOCK_INTERACTION_RANGE, -1.5, Operation.ADD_VALUE)
                .start(c -> {
                    Fx.p(c.w(), ParticleTypes.POOF, c.mid(), 20, 0.4, 0.05);
                    Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_PUFFER_FISH_BLOW_UP, 1f, 1.8f);
                }));

        add(new Effect("drunk", "Dizzy", Tier.ANNOYING, 0xBADC58, "The world spins and you stumble around.")
                .potion(StatusEffects.NAUSEA, 0)
                .tick((c, age) -> {
                    if (age % 35 != 0 || !c.p().isOnGround()) return;
                    double a = Fx.rand(0, Math.PI * 2);
                    Moves.push(c.p(), new Vec3d(Math.cos(a) * 0.35, 0.05, Math.sin(a) * 0.35));
                    Fx.p(c.w(), Fx.dust(0xBADC58, 1f), c.eye().add(0, 0.4, 0), 6, 0.3, 0);
                }));

        add(new Effect("creeping_dark", "Creeping Dark", Tier.ANNOYING, 0x2C3A47, "Darkness keeps closing in around you.")
                .potion(StatusEffects.DARKNESS, 0)
                .tick((c, age) -> {
                    if (age % 10 == 0) Fx.p(c.w(), ParticleTypes.SQUID_INK, c.mid(), 2, 0.5, 0.01);
                }));

        add(new Effect("monster_bait", "Monster Bait", Tier.ANNOYING, 0xEB4D4B, "You glow, and every monster within 40 blocks comes for you.")
                .potion(StatusEffects.GLOWING, 0)
                .tick((c, age) -> {
                    if (age % 40 != 0) return;
                    for (MobEntity m : c.w().getEntitiesByClass(MobEntity.class, Box.of(c.pos(), 80, 40, 80),
                            m -> m instanceof Monster && m.isAlive())) {
                        if (m.getTarget() == null && !c.p().isCreative() && !c.p().isSpectator()) m.setTarget(c.p());
                    }
                    Fx.ringOut(c.w(), Fx.dust(0xEB4D4B, 1f), c.pos().add(0, 0.2, 0), 0.5, 20, 0.4);
                    if (age % 160 == 0) Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1f, 1f);
                }));

        // =================================================================== CURSES: brutal
        add(new Effect("glass_bones", "Glass Bones", Tier.BRUTAL, 0xD6EAF8, "You take DOUBLE damage from everything.")
                .onHurt((c, src, amt) -> {
                    if (!c.p().isAlive()) return;
                    Hooks.extraDamage(c.p(), src, amt);
                    Fx.p(c.w(), Fx.block(Blocks.GLASS.getDefaultState()), c.mid(), 20, 0.3, 0.1);
                    Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_GLASS_BREAK, 0.8f, 1.3f);
                })
                .tick((c, age) -> {
                    if (age % 12 == 0) Fx.p(c.w(), Fx.dust(0xD6EAF8, 0.8f), c.mid(), 2, 0.4, 0);
                }));

        add(new Effect("cursed_flame", "Cursed Flame", Tier.BRUTAL, 0xE55039, "You're always on fire unless you're in water or rain.")
                .tick((c, age) -> {
                    if (age % 20 != 0) return;
                    ServerPlayerEntity p = c.p();
                    if (p.isTouchingWaterOrRain()) {
                        if (age % 60 == 0) Fx.p(c.w(), ParticleTypes.CLOUD, c.mid(), 4, 0.3, 0.02);
                        return;
                    }
                    p.setOnFireFor(3);
                    Fx.p(c.w(), ParticleTypes.FLAME, c.mid(), 6, 0.3, 0.03);
                }));

        add(new Effect("withering", "Withering", Tier.BRUTAL, 0x3D3D3D, "The Wither effect never leaves you.")
                .potion(StatusEffects.WITHER, 0)
                .tick((c, age) -> {
                    if (age % 15 == 0) Fx.p(c.w(), ParticleTypes.SMOKE, c.mid(), 4, 0.35, 0.01);
                }));

        add(new Effect("lightning_magnet", "Lightning Magnet", Tier.BRUTAL, 0xFFF200, "Lightning keeps striking where you stand. Watch for the warning ring and move!")
                .tick((c, age) -> {
                    if (age % 160 != 60) return;
                    Vec3d at = Moves.ground(c.w(), c.pos());
                    Anim.groundRing(c, at, 0xFFF200, 4f, 4, 22, 2);
                    Fx.sound(c.w(), at, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 2f);
                    Scheduler.repeat(c.p(), 28, a2 -> {
                        Fx.ring(c.w(), Fx.dust(0xFFF200, 1.3f), at.add(0, 0.15, 0), 1.6, 16, a2 * 0.4);
                        if (a2 % 4 == 0) Fx.zigzag(c.w(), ParticleTypes.ELECTRIC_SPARK, at.add(0, 6, 0), at.add(0, 2, 0), 4, 0.6);
                    });
                    Scheduler.later(c.p(), 28, () -> Anim.lightning(c.w(), at, false));
                }));

        add(new Effect("heavy", "Heavy", Tier.BRUTAL, 0x535C68, "You can't jump and you walk slowly. Holes become traps.")
                .attr(EntityAttributes.JUMP_STRENGTH, -1.0, Operation.ADD_MULTIPLIED_TOTAL)
                .potion(StatusEffects.SLOWNESS, 1)
                .start(c -> Fx.sound(c.w(), c.pos(), SoundEvents.BLOCK_ANVIL_LAND, 1f, 0.6f))
                .tick((c, age) -> {
                    if (age % 10 == 0 && moving(c.p())) Fx.p(c.w(), Fx.block(Blocks.STONE.getDefaultState()), c.pos(), 4, 0.3, 0);
                }));

        add(new Effect("unstable_core", "Unstable Core", Tier.BRUTAL, 0xFF6348, "Every 12 seconds you explode. Get away from your stuff!")
                .tick((c, age) -> {
                    int phase = age % 240;
                    ServerPlayerEntity p = c.p();
                    if (phase >= 180 && phase % 20 == 0) {
                        Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_CREEPER_PRIMED, 1f, 0.8f + (phase - 180) / 100f);
                        Fx.p(c.w(), Fx.dust(0xFF6348, 1.5f), c.mid(), 12, 0.5, 0);
                    }
                    if (phase >= 180 && phase % 2 == 0) Fx.sphere(c.w(), Fx.dust(0xFFFFFF, 0.8f), c.mid(), 1.6 - (phase - 180) / 60.0, 16);
                    if (phase != 239) return;
                    Vec3d at = c.mid();
                    c.w().createExplosion(null, at.x, at.y, at.z, 2.5f,
                            Config.get().curseBlockDamage ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE);
                    Hooks.extraDamage(p, c.w().getDamageSources().magic(), 4f);
                    Anim.flash(c, at, Vfx.Sprite.SHELL, 0xFF6348, 7f, 2, 2, 6);
                    Fx.shake(c.w(), at, 2.5f, 20);
                }));

        add(new Effect("sun_allergy", "Sun Allergy", Tier.BRUTAL, 0xF6E58D, "Like a zombie, you burn in daylight. Stay in the shade!")
                .tick((c, age) -> {
                    if (age % 20 != 0) return;
                    ServerPlayerEntity p = c.p();
                    ServerWorld w = c.w();
                    BlockPos head = BlockPos.ofFloored(c.eye());
                    boolean sun = w.getRegistryKey() == World.OVERWORLD && w.isDay() && !w.isRaining() && w.isSkyVisible(head);
                    if (!sun || p.isTouchingWater()) return;
                    p.setOnFireFor(4);
                    Fx.p(w, ParticleTypes.LARGE_SMOKE, c.mid(), 4, 0.3, 0.02);
                }));

        // =================================================================== CURSES: nearly impossible
        add(new Effect("one_heart", "One Heart", Tier.NEARLY_IMPOSSIBLE, 0xC0392B, "Your max health is ONE heart.")
                .attr(EntityAttributes.MAX_HEALTH, -0.9, Operation.ADD_MULTIPLIED_TOTAL)
                .tick((c, age) -> {
                    if (age % 20 == 0) Fx.p(c.w(), ParticleTypes.DAMAGE_INDICATOR, c.eye().add(0, 0.5, 0), 1, 0.1, 0);
                    if (age % 40 == 0) Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.6f, 1.4f);
                }));

        add(new Effect("meteor_hunted", "Meteor Hunted", Tier.NEARLY_IMPOSSIBLE, 0xFF2200, "Meteors keep falling right where you are. Keep running!")
                .tick((c, age) -> {
                    if (age % 70 != 20) return;
                    Vec3d v = c.p().getVelocity();
                    Vec3d target = c.pos().add(v.x * 10 + Fx.rand(-2, 2), 0, v.z * 10 + Fx.rand(-2, 2));
                    Moves.meteor(c, target, Blocks.MAGMA_BLOCK.getDefaultState(), 0xFF2200, 30, 14, 3f,
                            Config.get().curseBlockDamage, null);
                }));

        add(new Effect("the_swarm", "The Swarm", Tier.NEARLY_IMPOSSIBLE, 0x6D214F, "Monsters keep crawling out of the ground around you.")
                .tick((c, age) -> {
                    if (age % 200 != 40) return;
                    EntityType<?>[] types = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.HUSK, EntityType.ZOMBIE};
                    for (int i = 0; i < 3; i++) {
                        double a = Fx.rand(0, Math.PI * 2);
                        double d = Fx.rand(5, 9);
                        Vec3d at = Moves.ground(c.w(), c.pos().add(Math.cos(a) * d, 3, Math.sin(a) * d));
                        EntityType<?> type = types[(int) Fx.rand(0, types.length - 0.001)];
                        Scheduler.repeat(c.p(), 30, a2 -> {
                            Fx.spiral(c.w(), ParticleTypes.SOUL, at, 0.8, 2.2, 1.5, 6, a2 * 0.3);
                            Fx.p(c.w(), Fx.dust(0x6D214F, 1.4f), at.add(0, 0.2, 0), 4, 0.5, 0);
                        });
                        Scheduler.later(c.p(), 30, () -> {
                            var mob = type.spawn(c.w(), BlockPos.ofFloored(at), SpawnReason.EVENT);
                            if (mob instanceof MobEntity m) {
                                m.addCommandTag("proulette_swarm");
                                if (!c.p().isCreative() && !c.p().isSpectator()) m.setTarget(c.p());
                            }
                            Fx.p(c.w(), Fx.block(Blocks.DIRT.getDefaultState()), at.add(0, 0.5, 0), 30, 0.4, 0.1);
                            Fx.sound(c.w(), at, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 0.8f, 0.8f);
                        });
                    }
                    say(c.p(), "Something is coming out of the ground...", Formatting.DARK_PURPLE);
                }));

        add(new Effect("gravity_collapse", "Gravity Collapse", Tier.NEARLY_IMPOSSIBLE, 0x9980FA, "Gravity keeps flipping: you float up... then fall.")
                .tick((c, age) -> {
                    int phase = age % 180;
                    if (phase == 40) {
                        say(c.p(), "Gravity is flipping!", Formatting.LIGHT_PURPLE);
                        Fx.sound(c.w(), c.pos(), SoundEvents.ENTITY_SHULKER_SHOOT, 1f, 0.6f);
                    }
                    if (phase == 60) c.p().addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 50, 2, false, true, true));
                    if (phase >= 60 && phase < 110 && phase % 2 == 0)
                        Fx.ring(c.w(), Fx.dust(0x9980FA, 1f), c.pos(), 0.8, 10, phase * 0.3);
                }));

        add(new Effect("cursed_cocktail", "Cursed Cocktail", Tier.NEARLY_IMPOSSIBLE, 0x4A69BD, "Slowness III, Weakness II, Mining Fatigue II, Hunger II and Darkness, all at once.")
                .potion(StatusEffects.SLOWNESS, 2)
                .potion(StatusEffects.WEAKNESS, 1)
                .potion(StatusEffects.MINING_FATIGUE, 1)
                .potion(StatusEffects.HUNGER, 1)
                .potion(StatusEffects.DARKNESS, 0)
                .tick((c, age) -> {
                    if (age % 8 == 0) Fx.p(c.w(), ParticleTypes.WITCH, c.mid(), 3, 0.4, 0.02);
                }));
    }

    private static void unfreeze(MobEntity m) {
        m.removeCommandTag(Hooks.FROZEN);
        m.setAiDisabled(false);
    }

    /** Count of powers/curses, for the log. */
    public static int count() {
        return ALL.size();
    }
}
