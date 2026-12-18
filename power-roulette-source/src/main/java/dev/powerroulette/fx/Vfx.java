package dev.powerroulette.fx;

import dev.powerroulette.PowerRoulette;
import dev.powerroulette.mixin.BlockDisplayInvoker;
import dev.powerroulette.mixin.DisplayEntityInvoker;
import dev.powerroulette.mixin.ItemDisplayInvoker;
import dev.powerroulette.util.Scheduler;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real 3D visual effects built from display entities that show the mod's own textures
 * (glowing flares, shockwave rings, light pillars, lightning, wings, meteors...).
 * They are client-rendered by vanilla, full-bright, and smoothly animated.
 * Every effect removes itself; leftovers from a crash or quit are deleted when they load.
 */
public final class Vfx {

    public static final String TAG = "powerroulette_fx";

    public enum Sprite {
        FLARE, RING, SHELL, PILLAR, BOLT, WING, STAR, FISSURE, SPIKE;

        public Item item() {
            return FxItems.get(this);
        }
    }

    private static final Map<DisplayEntity, Long> EXPIRES = new HashMap<>();
    private static long tick;

    private Vfx() {
    }

    // ------------------------------------------------------------------ spawning

    private static void setup(ServerWorld w, DisplayEntity d, Vec3d pos, DisplayEntity.BillboardMode mode, int life) {
        DisplayEntityInvoker inv = (DisplayEntityInvoker) d;
        d.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0f, 0f);
        inv.pa$setBillboardMode(mode);
        inv.pa$setBrightness(new Brightness(15, 15));
        inv.pa$setViewRange(8f);
        inv.pa$setShadowRadius(0f);
        inv.pa$setTeleportDuration(2);
        d.addCommandTag(TAG);
        // register BEFORE spawning: the load event deletes any tagged effect it doesn't know about
        EXPIRES.put(d, tick + Math.max(1, life));
        if (!w.spawnEntity(d)) EXPIRES.remove(d);
    }

    /** A glowing textured sprite, tinted {@code rgb}. Starts at {@code scale}. */
    public static DisplayEntity.ItemDisplayEntity sprite(ServerWorld w, Vec3d pos, Sprite sprite, int rgb,
                                                        DisplayEntity.BillboardMode mode, float scale, int life) {
        DisplayEntity.ItemDisplayEntity d = EntityType.ITEM_DISPLAY.create(w, SpawnReason.TRIGGERED);
        if (d == null) return null;
        ItemStack stack = new ItemStack(sprite.item());
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(0xFF000000 | (rgb & 0xFFFFFF))));
        ItemDisplayInvoker inv = (ItemDisplayInvoker) d;
        inv.pa$setItemStack(stack);
        inv.pa$setItemDisplayContext(ItemDisplayContext.NONE);
        set(d, new Vector3f(), new Quaternionf(), new Vector3f(scale), 0);
        setup(w, d, pos, mode, life);
        return d;
    }

    /** A camera-facing glowing sprite (flares, shells, stars). */
    public static DisplayEntity.ItemDisplayEntity glow(ServerWorld w, Vec3d pos, Sprite sprite, int rgb, float scale, int life) {
        return sprite(w, pos, sprite, rgb, DisplayEntity.BillboardMode.CENTER, scale, life);
    }

    /** A real block shown at any size and rotation (meteors, debris). */
    public static DisplayEntity.BlockDisplayEntity block(ServerWorld w, Vec3d pos, BlockState state, float scale, int life) {
        DisplayEntity.BlockDisplayEntity d = EntityType.BLOCK_DISPLAY.create(w, SpawnReason.TRIGGERED);
        if (d == null) return null;
        ((BlockDisplayInvoker) d).pa$setBlockState(state);
        // block displays grow from a corner: center them on the position
        set(d, new Vector3f(-scale / 2f), new Quaternionf(), new Vector3f(scale), 0);
        setup(w, d, pos, DisplayEntity.BillboardMode.FIXED, life);
        return d;
    }

    // ------------------------------------------------------------------ animating

    /** Sets the shape now, or smoothly over {@code ticks}. */
    public static void set(DisplayEntity d, Vector3f translation, Quaternionf rotation, Vector3f scale, int ticks) {
        if (d == null) return;
        DisplayEntityInvoker inv = (DisplayEntityInvoker) d;
        inv.pa$setTransformation(new AffineTransformation(translation, rotation, scale, new Quaternionf()));
        inv.pa$setInterpolationDuration(Math.max(0, ticks));
        inv.pa$setStartInterpolation(0);
    }

    public static void scaleTo(DisplayEntity d, float scale, int ticks) {
        set(d, new Vector3f(), new Quaternionf(), new Vector3f(scale), ticks);
    }

    public static void scaleTo(DisplayEntity d, Vector3f scale, Quaternionf rot, int ticks) {
        set(d, new Vector3f(), rot, scale, ticks);
    }

    /** Block displays: keep them centered while scaling/rotating. */
    public static void blockTo(DisplayEntity d, float scale, Quaternionf rot, int ticks) {
        if (d == null) return;
        Vector3f half = new Vector3f(-scale / 2f);
        Vector3f t = rot.transform(half, new Vector3f());
        set(d, t, rot, new Vector3f(scale), ticks);
    }

    /** Spawned shapes can't animate on their first tick, so animations start one tick later. */
    public static void next(Entity owner, Runnable r) {
        Scheduler.later(owner, 1, r);
    }

    /** Grow (or shrink) a sprite from its spawn size to {@code to} over {@code ticks}, then optionally shrink away. */
    public static void pulse(Entity owner, DisplayEntity d, float to, int grow, int hold, int shrink) {
        if (d == null) return;
        next(owner, () -> scaleTo(d, to, grow));
        if (shrink > 0) Scheduler.later(owner, 1 + grow + hold, () -> scaleTo(d, 0.01f, shrink));
    }

    public static void moveTo(DisplayEntity d, Vec3d pos) {
        if (d == null || d.isRemoved()) return;
        d.refreshPositionAfterTeleport(pos);
    }

    public static void kill(DisplayEntity d) {
        if (d == null) return;
        EXPIRES.remove(d);
        if (!d.isRemoved()) d.discard();
    }

    public static void extend(DisplayEntity d, int moreTicks) {
        if (d != null && EXPIRES.containsKey(d)) EXPIRES.put(d, tick + moreTicks);
    }

    // ------------------------------------------------------------------ lifecycle

    public static void tick() {
        tick++;
        List<DisplayEntity> done = new ArrayList<>();
        for (Map.Entry<DisplayEntity, Long> e : EXPIRES.entrySet()) {
            if (e.getKey().isRemoved() || e.getValue() <= tick) done.add(e.getKey());
        }
        for (DisplayEntity d : done) kill(d);
    }

    /** Effects left behind by a crash/quit get deleted as soon as their chunk loads. */
    public static void onEntityLoad(Entity entity) {
        if (entity instanceof DisplayEntity d && d.getCommandTags().contains(TAG) && !EXPIRES.containsKey(d)) {
            d.discard();
        }
    }

    public static void clearAll() {
        for (DisplayEntity d : new ArrayList<>(EXPIRES.keySet())) {
            if (!d.isRemoved()) d.discard();
        }
        EXPIRES.clear();
    }

    public static int liveCount() {
        return EXPIRES.size();
    }

    static {
        PowerRoulette.LOG.debug("Vfx ready");
    }
}
